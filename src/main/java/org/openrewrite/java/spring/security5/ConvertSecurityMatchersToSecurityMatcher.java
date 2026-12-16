/*
 * Copyright 2026 the original author or authors.
 * <p>
 * Licensed under the Moderne Source Available License (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * <p>
 * https://docs.moderne.io/licensing/moderne-source-available-license
 * <p>
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.openrewrite.java.spring.security5;

import lombok.EqualsAndHashCode;
import lombok.Value;
import org.jspecify.annotations.Nullable;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.TypeUtils;

import static java.util.Collections.singletonList;
import static java.util.stream.Collectors.joining;

@EqualsAndHashCode(callSuper = false)
@Value
public class ConvertSecurityMatchersToSecurityMatcher extends Recipe {

    private static final String HTTP_SECURITY = "org.springframework.security.config.annotation.web.builders.HttpSecurity";
    private static final String ABSTRACT_REGISTRY = "org.springframework.security.config.annotation.web.AbstractRequestMatcherRegistry";

    private static final String HTTP_METHOD = "org.springframework.http.HttpMethod";
    private static final String REQUEST_MATCHER = "org.springframework.security.web.util.matcher.RequestMatcher";
    private static final String OR_REQUEST_MATCHER = "org.springframework.security.web.util.matcher.OrRequestMatcher";

    private static final MethodMatcher REQUEST_MATCHERS = new MethodMatcher(HTTP_SECURITY + " requestMatchers()");
    private static final MethodMatcher ANT_MATCHERS = new MethodMatcher(ABSTRACT_REGISTRY + " antMatchers(..)");
    private static final MethodMatcher MVC_MATCHERS = new MethodMatcher(ABSTRACT_REGISTRY + " mvcMatchers(..)", true);
    private static final MethodMatcher REGEX_MATCHERS = new MethodMatcher(ABSTRACT_REGISTRY + " regexMatchers(..)");
    private static final MethodMatcher REQUEST_MATCHER_MATCHERS = new MethodMatcher(ABSTRACT_REGISTRY + " requestMatchers(" + REQUEST_MATCHER + "[])");

    String displayName = "Convert `requestMatchers` chain to `securityMatcher`";

    String description = "Converts `HttpSecurity.requestMatchers().antMatchers(...)`, `requestMatchers().requestMatchers(RequestMatcher...)` and similar patterns to " +
            "`HttpSecurity.securityMatcher(...)`. The no-arg `requestMatchers()` method returns a `RequestMatcherConfigurer` " +
            "that is not a configurer in the lambda DSL sense, so it should be replaced with the `securityMatcher()` method " +
            "introduced in Spring Security 5.8.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(Preconditions.or(new UsesMethod<>(ANT_MATCHERS), new UsesMethod<>(MVC_MATCHERS), new UsesMethod<>(REGEX_MATCHERS), new UsesMethod<>(REQUEST_MATCHER_MATCHERS)), new JavaIsoVisitor<ExecutionContext>() {

            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                J.MethodInvocation mi = super.visitMethodInvocation(method, ctx);

                // Match antMatchers/mvcMatchers/regexMatchers/requestMatchers whose select is requestMatchers() on HttpSecurity
                if ((ANT_MATCHERS.matches(mi) || MVC_MATCHERS.matches(mi) || REGEX_MATCHERS.matches(mi) || REQUEST_MATCHER_MATCHERS.matches(mi)) &&
                        mi.getSelect() instanceof J.MethodInvocation && !isFollowedByAnotherMatcher(method)) {
                    J.MethodInvocation selectMi = (J.MethodInvocation) mi.getSelect();
                    if (REQUEST_MATCHERS.matches(selectMi) && selectMi.getSelect() != null) {
                        boolean regex = REGEX_MATCHERS.matches(mi);
                        boolean requestMatchers = REQUEST_MATCHER_MATCHERS.matches(mi);
                        if (regex) {
                            J.MethodInvocation withRequestMatcher = regexToRequestMatcher(mi, ctx);
                            if (withRequestMatcher == null) {
                                return mi;
                            }
                            mi = withRequestMatcher;
                        } else if (requestMatchers) {
                            if (mi.getArguments().size() > 1 || mi.getArguments().get(0).getType() instanceof JavaType.Array) {
                                // `securityMatcher` takes a single `RequestMatcher`
                                mi = orRequestMatcher(mi, ctx);
                            }
                        } else if (TypeUtils.isOfClassType(mi.getArguments().get(0).getType(), HTTP_METHOD)) {
                            // `HttpSecurity` has no `securityMatcher(HttpMethod, String...)` overload
                            return mi;
                        }

                        // Build method type for securityMatcher on HttpSecurity
                        JavaType.Method newMethodType = null;
                        if (mi.getMethodType() != null && selectMi.getMethodType() != null) {
                            JavaType.FullyQualified httpSecurityType = TypeUtils.asFullyQualified(
                                    selectMi.getMethodType().getDeclaringType());
                            if (httpSecurityType != null) {
                                newMethodType = mi.getMethodType()
                                        .withName("securityMatcher")
                                        .withDeclaringType(httpSecurityType)
                                        .withReturnType(httpSecurityType);
                                if (regex || requestMatchers) {
                                    newMethodType = newMethodType
                                            .withParameterNames(singletonList("requestMatcher"))
                                            .withParameterTypes(singletonList(JavaType.ShallowClass.build(REQUEST_MATCHER)));
                                }
                            }
                        }

                        // Use selectMi (requestMatchers) as base to preserve its formatting position,
                        // then replace method name and arguments from the outer matcher call
                        J.MethodInvocation result = selectMi
                                .withPrefix(mi.getPrefix())
                                .withName(selectMi.getName().withSimpleName("securityMatcher").withType(newMethodType))
                                .withMethodType(newMethodType);
                        return result.getPadding().withArguments(mi.getPadding().getArguments());
                    }
                }

                // Remove redundant .and() after securityMatcher transformation;
                // securityMatcher() already returns HttpSecurity, so .and() is a no-op
                if ("and".equals(mi.getSimpleName()) && mi.getSelect() instanceof J.MethodInvocation) {
                    J.MethodInvocation selectMi = (J.MethodInvocation) mi.getSelect();
                    if ("securityMatcher".equals(selectMi.getSimpleName())) {
                        return selectMi.withPrefix(mi.getPrefix());
                    }
                }

                return mi;
            }

            // `securityMatcher` returns `HttpSecurity`, so only `.and()` may follow the converted call
            private boolean isFollowedByAnotherMatcher(J.MethodInvocation method) {
                Object parent = getCursor().getParentTreeCursor().getValue();
                return parent instanceof J.MethodInvocation &&
                        ((J.MethodInvocation) parent).getSelect() == method &&
                        !"and".equals(((J.MethodInvocation) parent).getSimpleName());
            }

            private J.MethodInvocation orRequestMatcher(J.MethodInvocation requestMatchers, ExecutionContext ctx) {
                maybeAddImport(OR_REQUEST_MATCHER);
                String placeholders = requestMatchers.getArguments().stream()
                        .map(arg -> arg.getType() instanceof JavaType.Array ? "#{anyArray(" + REQUEST_MATCHER + ")}" : "#{any(" + REQUEST_MATCHER + ")}")
                        .collect(joining(", "));
                return JavaTemplate.builder("new OrRequestMatcher(" + placeholders + ")")
                        .imports(OR_REQUEST_MATCHER)
                        .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx, "spring-security-web-5.8"))
                        .build()
                        .apply(getCursor(), requestMatchers.getCoordinates().replaceArguments(), requestMatchers.getArguments().toArray());
            }

            private J.@Nullable MethodInvocation regexToRequestMatcher(J.MethodInvocation regexMatchers, ExecutionContext ctx) {
                RegexRequestMatchers matchers = RegexRequestMatchers.from(regexMatchers.getArguments(), getCursor());
                if (matchers == null) {
                    return null;
                }
                maybeAddImport(RegexRequestMatchers.REGEX_REQUEST_MATCHER);
                if (matchers.getCount() > 1) {
                    maybeAddImport(OR_REQUEST_MATCHER);
                }
                return matchers.template(matchers.getCount() == 1 ? "%s" : "new OrRequestMatcher(%s)", ctx)
                        .imports(OR_REQUEST_MATCHER)
                        .build()
                        .apply(getCursor(), regexMatchers.getCoordinates().replaceArguments(), matchers.getParameters());
            }
        });
    }
}
