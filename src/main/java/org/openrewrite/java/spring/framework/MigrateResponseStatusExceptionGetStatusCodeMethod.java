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
package org.openrewrite.java.spring.framework;

import lombok.Getter;
import org.jspecify.annotations.Nullable;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.Expression;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.TypeTree;
import org.openrewrite.java.tree.TypeUtils;

import java.util.concurrent.atomic.AtomicBoolean;

public class MigrateResponseStatusExceptionGetStatusCodeMethod extends Recipe {
    private static final MethodMatcher GET_STATUS_METHOD_MATCHER = new MethodMatcher(
            "org.springframework.web.server.ResponseStatusException getStatus()"
    );
    private static final String HTTP_STATUS_CODE_CLASS = "HttpStatusCode";
    private static final String FULL_HTTP_STATUS_CLASS = "org.springframework.http.HttpStatus";
    private static final String FULL_HTTP_STATUS_CODE_CLASS = "org.springframework.http.HttpStatusCode";

    @Getter
    final String displayName = "Migrate `ResponseStatusException#getStatus()` to `getStatusCode()`";

    @Getter
    final String description = "Migrate Spring Framework 5.3's `ResponseStatusException` method `getStatus()` to Spring Framework 6's `getStatusCode()`.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(new UsesMethod<>(GET_STATUS_METHOD_MATCHER), new JavaIsoVisitor<ExecutionContext>() {
            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                J.MethodInvocation mi = super.visitMethodInvocation(method, ctx);
                if (GET_STATUS_METHOD_MATCHER.matches(mi)) {
                    return JavaTemplate.builder("getStatusCode()")
                            .contextSensitive()
                            .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx,
                                    "spring-core-6",
                                    "spring-beans-6",
                                    "spring-web-6"))
                            .build()
                            .apply(getCursor(), mi.getCoordinates().replaceMethod());
                }
                return mi;
            }

            @Override
            public J.VariableDeclarations visitVariableDeclarations(J.VariableDeclarations multiVariable, ExecutionContext ctx) {
                J.VariableDeclarations vd = super.visitVariableDeclarations(multiVariable, ctx);
                if (vd.getTypeExpression() != null && TypeUtils.isOfClassType(vd.getTypeExpression().getType(), FULL_HTTP_STATUS_CLASS) &&
                        multiVariable.getVariables().stream().anyMatch(this::holdsStatusOfException)) {
                    JavaType.ShallowClass httpStatusCodeJavaType = JavaType.ShallowClass.build(FULL_HTTP_STATUS_CODE_CLASS);
                    vd = vd
                            .withTypeExpression(TypeTree.build(HTTP_STATUS_CODE_CLASS).withType(httpStatusCodeJavaType)
                                    .withPrefix(vd.getTypeExpression().getPrefix()))
                            .withVariables(ListUtils.map(vd.getVariables(), variable -> {
                                        if (variable.getVariableType() != null && TypeUtils.isAssignableTo(FULL_HTTP_STATUS_CLASS, variable.getType())) {
                                            return variable
                                                    .withVariableType(variable.getVariableType().withType(httpStatusCodeJavaType))
                                                    .withName(variable.getName().withType(httpStatusCodeJavaType).withFieldType(variable.getName().getFieldType().withType(httpStatusCodeJavaType)));
                                        }
                                        return variable;
                                    })
                            );
                    maybeRemoveImport(FULL_HTTP_STATUS_CLASS);
                    maybeAddImport(FULL_HTTP_STATUS_CODE_CLASS);
                }
                return vd;
            }

            private boolean holdsStatusOfException(J.VariableDeclarations.NamedVariable variable) {
                if (isStatusOfException(variable.getInitializer())) {
                    return true;
                }
                J.ClassDeclaration enclosing = getCursor().firstEnclosing(J.ClassDeclaration.class);
                return enclosing != null && new JavaIsoVisitor<AtomicBoolean>() {
                    @Override
                    public J.Assignment visitAssignment(J.Assignment assignment, AtomicBoolean found) {
                        if (isStatusOfException(assignment.getAssignment()) &&
                                isSameVariable(variable.getVariableType(), assignment.getVariable())) {
                            found.set(true);
                        }
                        return super.visitAssignment(assignment, found);
                    }
                }.reduce(enclosing, new AtomicBoolean()).get();
            }

            private boolean isStatusOfException(@Nullable Expression expression) {
                Expression value = expression == null ? null : expression.unwrap();
                if (value instanceof J.Ternary) {
                    return isStatusOfException(((J.Ternary) value).getTruePart()) ||
                            isStatusOfException(((J.Ternary) value).getFalsePart());
                }
                return GET_STATUS_METHOD_MATCHER.matches(value);
            }

            private boolean isSameVariable(JavaType.@Nullable Variable variable, Expression assigned) {
                J.Identifier name = assigned instanceof J.FieldAccess ? ((J.FieldAccess) assigned).getName() :
                        assigned instanceof J.Identifier ? (J.Identifier) assigned : null;
                return variable != null && name != null && name.getFieldType() != null &&
                        variable.getName().equals(name.getSimpleName()) &&
                        TypeUtils.isOfType(variable.getOwner(), name.getFieldType().getOwner());
            }
        });
    }
}
