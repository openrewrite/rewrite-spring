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
package org.openrewrite.java.spring.boot3;

import lombok.Getter;
import org.openrewrite.*;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.tree.Expression;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.TypeTree;
import org.openrewrite.java.tree.TypeUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

import static org.openrewrite.java.spring.internal.MethodDeclarations.withReturnTypeExpression;

public class PreciseBeanType extends Recipe {
    private static final String BEAN = "org.springframework.context.annotation.Bean";

    private static final List<String> BEAN_CONDITIONS = Arrays.asList(
            "org.springframework.boot.autoconfigure.condition.ConditionalOnBean",
            "org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean",
            "org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate"
    );

    private static final String MSG_KEY = "returnType";

    private static final Pattern ANONYMOUS_OR_LOCAL_CLASS = Pattern.compile("\\$\\d");

    @Getter
    final String displayName = "Bean methods should return concrete types";

    @Getter
    final String description = "Replace Bean method return types with concrete types being returned. This is required for Spring 6 AOT.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(new UsesType<>(BEAN, false), new JavaIsoVisitor<ExecutionContext>() {
            @Override
            public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration method, ExecutionContext ctx) {
                J.MethodDeclaration m = super.visitMethodDeclaration(method, ctx);
                // Only narrow the return type when every return statement returns the same type
                List<JavaType> returnTypes = getCursor().pollMessage(MSG_KEY);
                JavaType o = returnTypes != null && returnTypes.stream().allMatch(t -> TypeUtils.isOfType(returnTypes.get(0), t)) ? returnTypes.get(0) : null;
                if (o != null && (method.getReturnTypeExpression() != null && !TypeUtils.isOfType(o, method.getReturnTypeExpression().getType())) && isBeanMethod(m) && !hasConditionOnReturnType(m) && isNameable(o)) {
                    if (o instanceof JavaType.FullyQualified) {
                        JavaType.FullyQualified actualType = (JavaType.FullyQualified) o;
                        if (m.getReturnTypeExpression() instanceof J.Identifier) {
                            J.Identifier identifierReturnExpr = (J.Identifier) m.getReturnTypeExpression();
                            maybeAddImport(actualType);
                            if (identifierReturnExpr.getType() instanceof JavaType.FullyQualified) {
                                maybeRemoveImport((JavaType.FullyQualified) identifierReturnExpr.getType());
                            }
                            m = withReturnTypeExpression(m, identifierReturnExpr
                                    .withType(actualType)
                                    .withSimpleName(actualType.getClassName())
                            );
                        } else if (m.getReturnTypeExpression() instanceof J.FieldAccess) {
                            // A fully qualified return type
                            J.FieldAccess fieldAccessReturnExpr = (J.FieldAccess) m.getReturnTypeExpression();
                            maybeAddImport(actualType);
                            m = withReturnTypeExpression(m, TypeTree.build(actualType.getClassName())
                                    .withType(actualType)
                                    .withPrefix(fieldAccessReturnExpr.getPrefix())
                            );
                        } else if (m.getReturnTypeExpression() instanceof J.ParameterizedType) {
                            J.ParameterizedType parameterizedType = (J.ParameterizedType) m.getReturnTypeExpression();
                            boolean generic = !actualType.getTypeParameters().isEmpty();
                            if (generic && !hasTypeArgumentsOf(actualType, parameterizedType)) {
                                return m;
                            }
                            maybeAddImport(actualType);
                            if (parameterizedType.getType() instanceof JavaType.FullyQualified) {
                                maybeRemoveImport((JavaType.FullyQualified) parameterizedType.getType());
                            }
                            TypeTree clazz = TypeTree.build(actualType.getClassName()).withType(actualType instanceof JavaType.Parameterized ?
                                    ((JavaType.Parameterized) actualType).getType() : actualType);
                            m = withReturnTypeExpression(m, generic ?
                                    parameterizedType.withType(actualType).withClazz(clazz) :
                                    clazz.withPrefix(parameterizedType.getPrefix())
                            );
                        }

                    } else if (o instanceof JavaType.Array) {
                        JavaType.Array actualType = (JavaType.Array) o;
                        if (m.getReturnTypeExpression() instanceof J.ArrayType && actualType.getElemType() instanceof JavaType.FullyQualified) {
                            JavaType.FullyQualified actualElementType = (JavaType.FullyQualified) actualType.getElemType();
                            J.ArrayType arrayType = (J.ArrayType) m.getReturnTypeExpression();
                            maybeAddImport(actualElementType);
                            if (arrayType.getElementType().getType() instanceof JavaType.FullyQualified) {
                                maybeRemoveImport((JavaType.FullyQualified) arrayType.getElementType().getType());
                            }
                            m = withReturnTypeExpression(m, arrayType
                                    .withElementType(TypeTree.build(actualElementType.getClassName()).withType(actualElementType))
                                    .withType(actualType)
                            );
                        }
                    }
                }
                return m;
            }

            // A raw type has its own type variables as arguments, and takes the declared ones
            private boolean hasTypeArgumentsOf(JavaType.FullyQualified actualType, J.ParameterizedType declared) {
                List<JavaType> actual = actualType.getTypeParameters();
                List<Expression> arguments = declared.getTypeParameters();
                if (arguments == null || arguments.size() != actual.size()) {
                    return false;
                }
                for (int i = 0; i < actual.size(); i++) {
                    if (!(actual.get(i) instanceof JavaType.GenericTypeVariable) && !contains(arguments.get(i), actual.get(i))) {
                        return false;
                    }
                }
                return true;
            }

            private boolean contains(Expression argument, JavaType type) {
                if (!(argument instanceof J.Wildcard)) {
                    return TypeUtils.isOfType(argument.getType(), type);
                }
                J.Wildcard wildcard = (J.Wildcard) argument;
                if (wildcard.getBoundedType() == null) {
                    return true;
                }
                JavaType bound = wildcard.getBoundedType().getType();
                return wildcard.getBound() == J.Wildcard.Bound.Super ?
                        TypeUtils.isAssignableTo(type, bound) :
                        TypeUtils.isAssignableTo(bound, type);
            }

            private boolean isNameable(JavaType type) {
                JavaType t = type instanceof JavaType.Array ? ((JavaType.Array) type).getElemType() : type;
                return !(t instanceof JavaType.FullyQualified) ||
                       !ANONYMOUS_OR_LOCAL_CLASS.matcher(((JavaType.FullyQualified) t).getFullyQualifiedName()).find();
            }

            private boolean isBeanMethod(J.MethodDeclaration m) {
                for (J.Annotation leadingAnnotation : m.getLeadingAnnotations()) {
                    if (TypeUtils.isOfClassType(leadingAnnotation.getType(), BEAN)) {
                        return true;
                    }
                }
                return false;
            }

            // Spring Boot looks for beans of the method's return type when the condition names neither a type nor a bean
            private boolean hasConditionOnReturnType(J.MethodDeclaration m) {
                return m.getLeadingAnnotations().stream()
                        .filter(a -> BEAN_CONDITIONS.stream().anyMatch(c -> TypeUtils.isOfClassType(a.getType(), c)))
                        .anyMatch(a -> a.getArguments() == null || a.getArguments().stream().noneMatch(this::namesBean));
            }

            private boolean namesBean(Expression argument) {
                if (argument instanceof J.Empty) {
                    return false;
                }
                if (!(argument instanceof J.Assignment)) {
                    return true;
                }
                Expression attribute = ((J.Assignment) argument).getVariable();
                return attribute instanceof J.Identifier &&
                        Arrays.asList("value", "type", "name").contains(((J.Identifier) attribute).getSimpleName());
            }

            @Override
            public J.Return visitReturn(J.Return _return, ExecutionContext ctx) {
                if (_return.getExpression() != null && _return.getExpression().getType() != null) {
                    Cursor methodCursor = getCursor();
                    while (methodCursor != null && !(methodCursor.getValue() instanceof J.Lambda || methodCursor.getValue() instanceof J.MethodDeclaration)) {
                        methodCursor = methodCursor.getParent();
                    }
                    if (methodCursor != null && methodCursor.getValue() instanceof J.MethodDeclaration) {
                        methodCursor.computeMessageIfAbsent(MSG_KEY, k -> new ArrayList<JavaType>()).add(_return.getExpression().getType());
                    }
                }
                return super.visitReturn(_return, ctx);
            }
        });
    }
}
