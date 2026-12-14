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
import org.openrewrite.SourceFile;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.ChangeMethodName;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;

import java.util.List;

import static java.util.Collections.singletonList;

@EqualsAndHashCode(callSuper = false)
@Value
public class UseNewSecurityMatchers extends Recipe {

    private static final String HTTP_SECURITY_CLASS = "org.springframework.security.config.annotation.web.builders.HttpSecurity";
    private static final MethodMatcher HTTP_SECURITY_MATCHER = new MethodMatcher(HTTP_SECURITY_CLASS + " *Matcher(String)");
    private static final MethodMatcher REGEX_MATCHER = new MethodMatcher(HTTP_SECURITY_CLASS + " regexMatcher(String)");


    String displayName = "Use the new `securityMatcher()` method";

    String description = "In Spring Security 5.8, the `HttpSecurity#antMatcher()`, `HttpSecurity#mvcMatcher()`, `HttpSecurity#regexMatcher()`, and `HttpSecurity#requestMatcher()` methods were deprecated " +
            "in favor of new `HttpSecurity#securityMatcher()` method. Refer to the [Spring Security docs](https://docs.spring.io/spring-security/reference/5.8/migration/servlet/config.html#use-new-security-matchers) " +
            "for more information.";

    @Override
    public List<Recipe> getRecipeList() {
        return singletonList(new ChangeMethodName(HTTP_SECURITY_CLASS + " requestMatcher(org.springframework.security.web.util.matcher.RequestMatcher)", "securityMatcher", null, null));
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(Preconditions.or(new UsesMethod<>(REGEX_MATCHER), new UsesMethod<>(HTTP_SECURITY_MATCHER)), new JavaIsoVisitor<ExecutionContext>() {

            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                J.MethodInvocation mi = super.visitMethodInvocation(method, ctx);
                if (!(getCursor().firstEnclosing(SourceFile.class) instanceof J.CompilationUnit)) {
                    // A `JavaTemplate` prints the code around the call as Java, which fails on other languages such as
                    // Kotlin, so rename the call instead, or template it without its select and put that back.
                    if (REGEX_MATCHER.matches(mi) && mi.getSelect() != null) {
                        RegexRequestMatchers matchers = RegexRequestMatchers.from(mi.getArguments());
                        if (matchers == null) {
                            return mi;
                        }
                        maybeAddImport(RegexRequestMatchers.REGEX_REQUEST_MATCHER);
                        J.MethodInvocation withoutSelect = mi.withSelect(null);
                        J.MethodInvocation applied = RegexRequestMatchers.withKotlinEnumName(matchers.template("securityMatcher(%s)", ctx)
                                .build()
                                .apply(new Cursor(getCursor().getParent(), withoutSelect), withoutSelect.getCoordinates().replaceMethod(), matchers.getParameters()), getCursor());
                        return applied.getPadding().withSelect(mi.getPadding().getSelect());
                    }
                    if (HTTP_SECURITY_MATCHER.matches(mi) && !REGEX_MATCHER.matches(mi) && mi.getMethodType() != null &&
                            !"securityMatcher".equals(mi.getSimpleName())) {
                        JavaType.Method newMethodType = mi.getMethodType().withName("securityMatcher");
                        return mi
                                .withName(mi.getName().withSimpleName("securityMatcher").withType(newMethodType))
                                .withMethodType(newMethodType);
                    }
                    return mi;
                }
                if (REGEX_MATCHER.matches(mi)) {
                    RegexRequestMatchers matchers = RegexRequestMatchers.from(mi.getArguments());
                    if (matchers == null) {
                        return mi;
                    }
                    maybeAddImport(RegexRequestMatchers.REGEX_REQUEST_MATCHER);
                    return matchers.template("securityMatcher(%s)", ctx)
                            .contextSensitive()
                            .build()
                            .apply(getCursor(), mi.getCoordinates().replaceMethod(), matchers.getParameters());
                }
                if (HTTP_SECURITY_MATCHER.matches(mi) && mi.getMethodType() != null &&
                        !"securityMatcher".equals(mi.getSimpleName())) {
                    return securityMatcherTemplate(ctx).apply(getCursor(), mi.getCoordinates().replaceMethod(), mi.getArguments().get(0));
                }
                return mi;
            }

            private JavaTemplate securityMatcherTemplate(ExecutionContext ctx) {
                return JavaTemplate.builder("securityMatcher(#{any(String)})")
                        .contextSensitive()
                        .javaParser(JavaParser.fromJavaVersion()
                                .classpathFromResources(ctx, "spring-security-web-5.8.+", "spring-security-config-5.8.+"))
                        .build();
            }
        });
    }
}
