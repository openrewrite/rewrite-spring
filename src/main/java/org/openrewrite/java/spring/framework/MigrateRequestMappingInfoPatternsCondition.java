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
package org.openrewrite.java.spring.framework;

import lombok.Getter;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.Expression;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;

import java.util.concurrent.atomic.AtomicBoolean;

public class MigrateRequestMappingInfoPatternsCondition extends Recipe {

    private static final String REQUEST_MAPPING_INFO = "org.springframework.web.servlet.mvc.method.RequestMappingInfo";
    private static final MethodMatcher GET_PATTERNS_CONDITION = new MethodMatcher(REQUEST_MAPPING_INFO + " getPatternsCondition()");
    private static final MethodMatcher GET_PATTERNS = new MethodMatcher(
            "org.springframework.web.servlet.mvc.condition.PatternsRequestCondition getPatterns()");

    @Getter
    final String displayName = "Read `RequestMappingInfo` patterns with `getPatternValues()`";

    @Getter
    final String description = "`RequestMappingInfo#getPatternsCondition()` is `null` when parsed `PathPattern`s are in use, " +
            "which Spring Framework 6.0 made the default for `@EnableWebMvc` applications and Spring Boot 2.6 for the others. " +
            "Code that read the mapped URLs through it then finds none, such as a list of URLs that are permitted anonymously. " +
            "This recipe replaces `getPatternsCondition().getPatterns()` with `getPatternValues()`, which reads whichever patterns " +
            "condition is active. A `getPatternsCondition()` null check in the same method becomes a check of " +
            "`getActivePatternsCondition()` once nothing else in the method reads the `PatternsRequestCondition`.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(new UsesMethod<>(GET_PATTERNS_CONDITION), new JavaIsoVisitor<ExecutionContext>() {

            @Override
            public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration method, ExecutionContext ctx) {
                J.MethodDeclaration m = super.visitMethodDeclaration(method, ctx);
                if (m == method || m.getBody() == null || readsPatternsCondition(m.getBody())) {
                    return m;
                }
                // Only null checks are left, and the active patterns condition is never null
                return (J.MethodDeclaration) new JavaIsoVisitor<ExecutionContext>() {
                    @Override
                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation mi, ExecutionContext ctx) {
                        J.MethodInvocation m = super.visitMethodInvocation(mi, ctx);
                        return GET_PATTERNS_CONDITION.matches(m) ? rename(m, "getActivePatternsCondition") : m;
                    }
                }.visitNonNull(m, ctx, getCursor().getParentOrThrow());
            }

            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                J.MethodInvocation m = super.visitMethodInvocation(method, ctx);
                if (GET_PATTERNS.matches(m) && m.getSelect() instanceof J.MethodInvocation &&
                    GET_PATTERNS_CONDITION.matches(m.getSelect())) {
                    return rename((J.MethodInvocation) m.getSelect(), "getPatternValues").withPrefix(m.getPrefix());
                }
                return m;
            }
        });
    }

    private static boolean readsPatternsCondition(J tree) {
        return new JavaIsoVisitor<AtomicBoolean>() {
            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, AtomicBoolean found) {
                if (GET_PATTERNS_CONDITION.matches(method) && !isNullCheck(getCursor().getParentTreeCursor().getValue(), method)) {
                    found.set(true);
                    return method;
                }
                return super.visitMethodInvocation(method, found);
            }
        }.reduce(tree, new AtomicBoolean()).get();
    }

    private static boolean isNullCheck(Object parent, Expression operand) {
        if (!(parent instanceof J.Binary)) {
            return false;
        }
        J.Binary binary = (J.Binary) parent;
        if (binary.getOperator() != J.Binary.Type.Equal && binary.getOperator() != J.Binary.Type.NotEqual) {
            return false;
        }
        Expression other = binary.getLeft() == operand ? binary.getRight() : binary.getLeft();
        return other instanceof J.Literal && ((J.Literal) other).getValue() == null;
    }

    private static J.MethodInvocation rename(J.MethodInvocation m, String name) {
        JavaType.Method type = m.getMethodType();
        if (type != null) {
            JavaType.Method declared = type.getDeclaringType().getMethods().stream()
                    .filter(candidate -> name.equals(candidate.getName()) && candidate.getParameterTypes().isEmpty())
                    .findFirst()
                    .orElse(null);
            type = declared != null ? declared : type.withName(name);
        }
        return m.withName(m.getName().withSimpleName(name).withType(type)).withMethodType(type);
    }
}
