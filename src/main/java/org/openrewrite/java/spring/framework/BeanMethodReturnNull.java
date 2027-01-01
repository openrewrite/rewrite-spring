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
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.AnnotationMatcher;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.service.AnnotationService;
import org.openrewrite.java.tree.*;

import java.util.List;

import static org.openrewrite.java.spring.internal.MethodDeclarations.withReturnTypeExpression;

public class BeanMethodReturnNull extends Recipe {
    private static final String BEAN_ANNOTATION_FQN = "org.springframework.context.annotation.Bean";
    private static final AnnotationMatcher BEAN_ANNOTATION_MATCHER = new AnnotationMatcher("@" + BEAN_ANNOTATION_FQN);
    private static final String MSG_RETURN_VOID = "RETURN_VOID";

    @Getter
    final String displayName = "`@Bean` methods may not return `void`";

    @Getter
    final String description = "Make `@Bean` methods return `Object` instead of `void`.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(new UsesType<>(BEAN_ANNOTATION_FQN, false), new JavaIsoVisitor<ExecutionContext>() {
            @Override
            public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration md, ExecutionContext ctx) {
                // When the method is annotated with @Bean and it is not an override method
                if (service(AnnotationService.class).matches(getCursor(), BEAN_ANNOTATION_MATCHER) &&
                        !TypeUtils.isOverride(md.getMethodType()) && md.getBody() != null &&
                        md.getReturnTypeExpression() != null && md.getReturnTypeExpression().getType() == JavaType.Primitive.Void) {

                    // Add `return null;` unless the method ends with a `return` or a `throw`
                    List<Statement> statements = md.getBody().getStatements();
                    Statement last = statements.isEmpty() ? null : statements.get(statements.size() - 1);
                    if (!(last instanceof J.Return || last instanceof J.Throw)) {
                        md = JavaTemplate.apply("return null;", updateCursor(md), md.getBody().getCoordinates().lastStatement());
                    }

                    // Change the return type to `Object`
                    md = withReturnTypeExpression(md, TypeTree.build("Object")
                            .withType(JavaType.buildType("java.lang.Object"))
                            .withPrefix(md.getReturnTypeExpression().getPrefix()));

                    getCursor().putMessage(MSG_RETURN_VOID, true);
                }

                return super.visitMethodDeclaration(md, ctx);
            }

            // Change `return;` to `return null;`
            @Override
            public J.Return visitReturn(J.Return _return, ExecutionContext ctx) {
                if (_return.getExpression() == null && getCursor().getNearestMessage(MSG_RETURN_VOID, false)) {
                    return JavaTemplate.apply("return null;", getCursor(), _return.getCoordinates().replace());
                }
                return super.visitReturn(_return, ctx);
            }

            // Do not traverse down into lambda and new class to avoid adding `return null;` there
            @Override
            public J.Lambda visitLambda(J.Lambda lambda, ExecutionContext ctx) {
                return lambda;
            }

            @Override
            public J.NewClass visitNewClass(J.NewClass newClass, ExecutionContext ctx) {
                return newClass;
            }
        });
    }
}
