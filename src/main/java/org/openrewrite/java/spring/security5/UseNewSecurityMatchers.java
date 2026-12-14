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
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.ChangeMethodName;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;

import java.util.Arrays;
import java.util.List;

import static java.util.Collections.singletonList;

@EqualsAndHashCode(callSuper = false)
@Value
public class UseNewSecurityMatchers extends Recipe {

    private static final String HTTP_SECURITY_CLASS = "org.springframework.security.config.annotation.web.builders.HttpSecurity";
    private static final MethodMatcher REGEX_MATCHER = new MethodMatcher(HTTP_SECURITY_CLASS + " regexMatcher(String)");
    private static final String REQUEST_MATCHER = "org.springframework.security.web.util.matcher.RequestMatcher";


    String displayName = "Use the new `securityMatcher()` method";

    String description = "In Spring Security 5.8, the `HttpSecurity#antMatcher()`, `HttpSecurity#mvcMatcher()`, `HttpSecurity#regexMatcher()`, and `HttpSecurity#requestMatcher()` methods were deprecated " +
            "in favor of new `HttpSecurity#securityMatcher()` method. Refer to the [Spring Security docs](https://docs.spring.io/spring-security/reference/5.8/migration/servlet/config.html#use-new-security-matchers) " +
            "for more information.";

    @Override
    public List<Recipe> getRecipeList() {
        // Each takes the same argument as the `securityMatcher` that replaces it
        return Arrays.asList(
                new ChangeMethodName(HTTP_SECURITY_CLASS + " antMatcher(String)", "securityMatcher", null, null),
                new ChangeMethodName(HTTP_SECURITY_CLASS + " mvcMatcher(String)", "securityMatcher", null, null),
                new ChangeMethodName(HTTP_SECURITY_CLASS + " requestMatcher(" + REQUEST_MATCHER + ")", "securityMatcher", null, null));
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(new UsesMethod<>(REGEX_MATCHER), new JavaIsoVisitor<ExecutionContext>() {
            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                J.MethodInvocation mi = super.visitMethodInvocation(method, ctx);
                if (!REGEX_MATCHER.matches(mi) || mi.getSelect() == null || mi.getMethodType() == null) {
                    return mi;
                }
                RegexRequestMatchers matchers = RegexRequestMatchers.from(mi.getArguments(), getCursor());
                if (matchers == null) {
                    return mi;
                }
                maybeAddImport(RegexRequestMatchers.REGEX_REQUEST_MATCHER);
                JavaType.Method securityMatcher = mi.getMethodType()
                        .withName("securityMatcher")
                        .withParameterTypes(singletonList(JavaType.ShallowClass.build(REQUEST_MATCHER)));
                J.MethodInvocation replaced = matchers.replace("securityMatcher", mi, getCursor(), ctx);
                return replaced.withName(replaced.getName().withType(securityMatcher));
            }
        });
    }
}
