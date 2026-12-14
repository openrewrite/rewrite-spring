/*
 * Copyright 2024 the original author or authors.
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
import org.openrewrite.Cursor;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;

import static java.util.Collections.singletonList;

@EqualsAndHashCode(callSuper = false)
@Value
public class UseNewRequestMatchers extends Recipe {

    private static final String CLAZZ = "org.springframework.security.config.annotation.web.AbstractRequestMatcherRegistry";
    private static final MethodMatcher ANT_MATCHERS = new MethodMatcher(CLAZZ + " antMatchers(..)");
    private static final MethodMatcher MVC_MATCHERS = new MethodMatcher(CLAZZ + " mvcMatchers(..)", true);
    private static final MethodMatcher REGEX_MATCHERS = new MethodMatcher(CLAZZ + " regexMatchers(..)");
    private static final String REQUEST_MATCHER = "org.springframework.security.web.util.matcher.RequestMatcher";
    private static final MethodMatcher CSRF_MATCHERS = new MethodMatcher("org.springframework.security.config.annotation.web.configurers.CsrfConfigurer ignoringAntMatchers(..)");

    String displayName = "Use the new `requestMatchers` methods";

    String description = "In Spring Security 5.8, the `antMatchers`, `mvcMatchers`, and `regexMatchers` methods were deprecated " +
            "in favor of new `requestMatchers` methods. Refer to the [Spring Security docs](https://docs.spring.io/spring-security/reference/5.8/migration/servlet/config.html#use-new-requestmatchers) " +
            "for more information.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(Preconditions.or(
                        new UsesMethod<>(ANT_MATCHERS),
                        new UsesMethod<>(MVC_MATCHERS),
                        new UsesMethod<>(REGEX_MATCHERS),
                        new UsesMethod<>(CSRF_MATCHERS)),
                new JavaIsoVisitor<ExecutionContext>() {
                    @Override
                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                        J.MethodInvocation mi = super.visitMethodInvocation(method, ctx);
                        if (REGEX_MATCHERS.matches(mi) && mi.getSelect() != null) {
                            return regexToRequestMatchers(mi, ctx);
                        }
                        boolean isCsrfMatcher = CSRF_MATCHERS.matches(mi);
                        if ((ANT_MATCHERS.matches(mi) || MVC_MATCHERS.matches(mi) || isCsrfMatcher) &&
                                mi.getSelect() != null && mi.getMethodType() != null) {
                            // The replacement takes the same arguments, so renaming the call is enough. A `JavaTemplate`
                            // would print the select as Java, which fails on other languages such as Kotlin's `?.`.
                            String replacementMethodName = isCsrfMatcher ? "ignoringRequestMatchers" : "requestMatchers";
                            JavaType.Method newMethodType = mi.getMethodType().withName(replacementMethodName);
                            return mi
                                    .withName(mi.getName().withSimpleName(replacementMethodName).withType(newMethodType))
                                    .withMethodType(newMethodType);
                        }
                        return mi;
                    }

                    private J.MethodInvocation regexToRequestMatchers(J.MethodInvocation mi, ExecutionContext ctx) {
                        RegexRequestMatchers matchers = RegexRequestMatchers.from(mi.getArguments());
                        if (matchers == null || mi.getMethodType() == null) {
                            return mi;
                        }
                        maybeAddImport(RegexRequestMatchers.REGEX_REQUEST_MATCHER);
                        // The select is put back below, so the template doesn't have to print it, which fails on
                        // other languages such as Kotlin's `?.`
                        J.MethodInvocation withoutSelect = mi.withSelect(null);
                        J.MethodInvocation applied = RegexRequestMatchers.withKotlinEnumName(matchers.template("requestMatchers(%s)", ctx)
                                .build().apply(new Cursor(getCursor().getParent(), withoutSelect), withoutSelect.getCoordinates().replaceMethod(), matchers.getParameters()), getCursor());
                        JavaType.Method newMethodType = mi.getMethodType()
                                .withName("requestMatchers")
                                .withParameterNames(singletonList("requestMatchers"))
                                .withParameterTypes(singletonList(new JavaType.Array(null, JavaType.ShallowClass.build(REQUEST_MATCHER), null)));
                        return applied.getPadding().withSelect(mi.getPadding().getSelect())
                                .withName(mi.getName().withSimpleName("requestMatchers").withType(newMethodType))
                                .withMethodType(newMethodType);
                    }
                });
    }
}
