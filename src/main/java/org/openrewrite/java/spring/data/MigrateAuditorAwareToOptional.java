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
package org.openrewrite.java.spring.data;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.openrewrite.*;
import org.openrewrite.java.*;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.spring.util.MemberReferenceToMethodInvocation;
import org.openrewrite.java.tree.*;
import org.openrewrite.marker.Markers;

import static java.util.Collections.singletonList;
import static org.openrewrite.java.spring.internal.MethodDeclarations.withReturnTypeExpression;

public class MigrateAuditorAwareToOptional extends Recipe {

    private static final TypeMatcher IS_AUDITOR_AWARE = new TypeMatcher("org.springframework.data.domain.AuditorAware", true);
    private static final MethodMatcher IS_CURRENT_AUDITOR = new MethodMatcher("org.springframework.data.domain.AuditorAware getCurrentAuditor()", true);
    private static final TypeMatcher IS_OPTIONAL = new TypeMatcher("java.util.Optional");

    @Getter
    final String displayName = "Make AuditorAware.getCurrentAuditor return `Optional`";

    @Getter
    final String description = "As of Spring boot 2.0, the `AuditorAware.getCurrentAuditor` method should return an `Optional`. " +
            "This recipe will update the implementations of this method to return an `Optional` using the `ofNullable`.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        ImplementationVisitor implementationVisitor = new ImplementationVisitor();
        FunctionalVisitor functionalVisitor = new FunctionalVisitor(implementationVisitor);
        return Preconditions.check(new UsesType<>("org.springframework.data.domain.AuditorAware", true), new JavaIsoVisitor<ExecutionContext>() {
            @Override
            public @Nullable J visit(@Nullable Tree tree, ExecutionContext ctx) {
                tree = implementationVisitor.visit(tree, ctx);
                tree = functionalVisitor.visit(tree, ctx);
                return (J) tree;
            }
        });
    }

    private static class ImplementationVisitor extends JavaIsoVisitor<ExecutionContext> {
        @Override
        public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration method, ExecutionContext ctx) {
            TypeTree returnType = method.getReturnTypeExpression();
            if (method.getMethodType() == null || !IS_CURRENT_AUDITOR.matches(method.getMethodType()) ||
                    returnType == null || returnType.getType() == null || IS_OPTIONAL.matches(returnType.getType())) {
                return method;
            }
            // `java.util.Optional<T>` around the declared type, which the parser makes a parameterized type of
            J.ParameterizedType optional = new J.ParameterizedType(Tree.randomId(), returnType.getPrefix(), Markers.EMPTY,
                    TypeTree.build("java.util.Optional"),
                    JContainer.build(singletonList(JRightPadded.build(returnType.withPrefix(Space.EMPTY)))),
                    new JavaType.Parameterized(null, JavaType.ShallowClass.build("java.util.Optional"),
                            singletonList(returnType.getType())));
            J.MethodDeclaration md = withReturnTypeExpression(super.visitMethodDeclaration(method, ctx), optional);
            doAfterVisit(ShortenFullyQualifiedTypeReferences.modifyOnly(md));
            maybeAddImport("java.util.Optional");
            return md;
        }

        @Override
        public J.Lambda visitLambda(J.Lambda lambda, ExecutionContext ctx) {
            // A `return` in a nested lambda belongs to the lambda, not to `getCurrentAuditor`
            return lambda;
        }

        @Override
        public J.Return visitReturn(J.Return return_, ExecutionContext ctx) {
            Expression expression = return_.getExpression();
            if (expression == null || IS_OPTIONAL.matches(expression.getType())) {
                return return_;
            }
            J.Return altered = JavaTemplate.builder("Optional.ofNullable(#{any()})")
                    .imports("java.util.Optional")
                    .build()
                    .apply(getCursor(), expression.getCoordinates().replace(), expression);
            if (altered == null) {
                return return_;
            }
            maybeAddImport("java.util.Optional");

            return altered;
        }
    }

    @RequiredArgsConstructor
    private static class FunctionalVisitor extends JavaIsoVisitor<ExecutionContext> {
        private final JavaIsoVisitor<ExecutionContext> implementationVisitor;

        @Override
        public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration method, ExecutionContext ctx) {
            if (!IS_AUDITOR_AWARE.matches(method.getReturnTypeExpression()) || method.getBody() == null || method.getBody().getStatements().size() != 1) {
                return method;
            }
            Statement statement = method.getBody().getStatements().get(0);
            if (!(statement instanceof J.Return)) {
                return method;
            }
            return super.visitMethodDeclaration(method, ctx);
        }

        @Override
        public J.Return visitReturn(J.Return return_, ExecutionContext ctx) {
            Expression expression = return_.getExpression();
            if (expression instanceof J.MemberReference) {
                J.MemberReference memberReference = (J.MemberReference) expression;
                JavaType.Method methodType = memberReference.getMethodType();
                if (methodType == null || IS_OPTIONAL.matches(methodType.getReturnType())) {
                    return return_;
                }
                expression = (Expression) new MemberReferenceToMethodInvocation().visitNonNull(memberReference, ctx, new Cursor(getCursor(), expression).getParent());
            }
            if (expression instanceof J.Lambda) {
                J.Lambda lambda = (J.Lambda) expression;
                J body = lambda.getBody();
                if (body instanceof J.MethodInvocation &&
                        (((J.MethodInvocation) body).getMethodType() != null && IS_OPTIONAL.matches(((J.MethodInvocation) body).getMethodType().getReturnType()))) {
                    return return_;
                }
                if (body instanceof Expression && !IS_OPTIONAL.matches(((Expression) body).getType())) {
                    body = JavaTemplate.builder("Optional.ofNullable(#{any()})")
                            .contextSensitive()
                            .imports("java.util.Optional")
                            .build()
                            .apply(new Cursor(getCursor(), lambda), lambda.getCoordinates().replace(), body);
                    JavaType.Method methodType = ((J.MethodInvocation) body).getMethodType();
                    if (methodType != null) {
                        methodType = methodType.withReturnType(JavaType.buildType("java.util.Optional"));
                    }
                    body = ((J.MethodInvocation) body).withMethodType(methodType);
                    maybeAddImport("java.util.Optional");
                    return return_.withExpression(lambda.withBody(body));
                }
                if (body instanceof J.Block) {
                    maybeAddImport("java.util.Optional");
                    return return_.withExpression(lambda.withBody(
                            implementationVisitor.visitNonNull(body, ctx, new Cursor(getCursor(), lambda))));
                }
                return return_;
            }
            if (expression instanceof J.MethodInvocation) {
                JavaType.Method methodType = ((J.MethodInvocation) expression).getMethodType();
                if (methodType != null && (IS_OPTIONAL.matches(methodType.getReturnType()) || IS_AUDITOR_AWARE.matches(methodType.getReturnType()))) {
                    return return_;
                }
                maybeAddImport("java.util.Optional");
                return return_.withExpression(JavaTemplate.builder("Optional.ofNullable(#{any()})")
                        .imports("java.util.Optional")
                        .build()
                        .apply(new Cursor(getCursor(), expression), expression.getCoordinates().replace(), expression));
            }
            if (expression instanceof J.NewClass && IS_AUDITOR_AWARE.matches(((J.NewClass) expression).getClazz().getType())) {
                implementationVisitor.setCursor(new Cursor(getCursor(), expression));
                maybeAddImport("java.util.Optional");
                return return_.withExpression((J.NewClass) implementationVisitor.visit(expression, ctx, getCursor().getParentTreeCursor()));
            }
            return return_;
        }
    }
}
