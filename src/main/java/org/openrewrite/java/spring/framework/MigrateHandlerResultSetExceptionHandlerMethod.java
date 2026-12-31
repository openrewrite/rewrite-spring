/*
 * Copyright 2025 the original author or authors.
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
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.J;

public class MigrateHandlerResultSetExceptionHandlerMethod extends Recipe {

    private static final String HANDLER_RESULT = "org.springframework.web.reactive.HandlerResult";

    private static final MethodMatcher METHOD_MATCHER = new MethodMatcher(HANDLER_RESULT + " setExceptionHandler(java.util.function.Function)");

    @Getter
    final String displayName = "Migrate `org.springframework.web.reactive.HandlerResult.setExceptionHandler` method";

    @Getter
    final String description = "`org.springframework.web.reactive.HandlerResult.setExceptionHandler(Function<Throwable, Mono<HandlerResult>>)` was deprecated, in favor of `setExceptionHandler(DispatchExceptionHandler)`.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(new UsesMethod<>(METHOD_MATCHER), new JavaIsoVisitor<ExecutionContext>() {

            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                J.MethodInvocation m = super.visitMethodInvocation(method, ctx);
                if (METHOD_MATCHER.matches(m)) {
                    if (m.getArguments().get(0) instanceof J.Identifier) {
                        return JavaTemplate.apply("(exchange, ex) ->  #{any()}.apply(ex)", getCursor(), m.getCoordinates().replaceArguments(), m.getArguments().get(0));
                    }
                    if (m.getArguments().get(0) instanceof J.Lambda) {
                        J.Lambda lambda = (J.Lambda) m.getArguments().get(0);
                        // The body refers to the exception by the name the lambda gave it
                        J exception = lambda.getParameters().getParameters().get(0);
                        String ex = exception instanceof J.VariableDeclarations ?
                                ((J.VariableDeclarations) exception).getVariables().get(0).getSimpleName() : "ex";
                        String exchange = "exchange".equals(ex) ? "serverWebExchange" : "exchange";
                        return JavaTemplate.apply("(" + exchange + ", " + ex + ") ->  #{any()}", getCursor(), m.getCoordinates().replaceArguments(), lambda.getBody());
                    }
                }
                return m;
            }
        });
    }

}
