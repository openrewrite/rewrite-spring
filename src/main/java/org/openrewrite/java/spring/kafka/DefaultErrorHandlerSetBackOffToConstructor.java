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
package org.openrewrite.java.spring.kafka;

import lombok.Getter;
import org.jspecify.annotations.Nullable;
import org.openrewrite.*;
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.JavaVisitor;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.Expression;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.Statement;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

public class DefaultErrorHandlerSetBackOffToConstructor extends Recipe {

    private static final String DEFAULT_ERROR_HANDLER = "org.springframework.kafka.listener.DefaultErrorHandler";
    private static final MethodMatcher NO_ARG_CONSTRUCTOR = new MethodMatcher(DEFAULT_ERROR_HANDLER + " <constructor>()");
    private static final MethodMatcher SET_BACK_OFF = new MethodMatcher(DEFAULT_ERROR_HANDLER + " setBackOff(org.springframework.util.backoff.BackOff)");

    @Getter
    final String displayName = "Move `DefaultErrorHandler.setBackOff(BackOff)` to the constructor";

    @Getter
    final String description = "`DefaultErrorHandler` does not have a `setBackOff(BackOff)` method; " +
            "pass the `BackOff` to the constructor instead.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(new UsesMethod<>(SET_BACK_OFF), new JavaVisitor<ExecutionContext>() {

            @Override
            public J visitBlock(J.Block block, ExecutionContext ctx) {
                J.Block withBackOffDeclared = block.withStatements(declareBackOffFirst(block.getStatements()));
                updateCursor(withBackOffDeclared);
                J.Block b = (J.Block) super.visitBlock(withBackOffDeclared, ctx);
                Set<UUID> toRemove = getCursor().getMessage("SET_BACK_OFF_TO_REMOVE");
                if (toRemove == null || toRemove.isEmpty()) {
                    return b;
                }
                return b.withStatements(ListUtils.filter(b.getStatements(), s -> !toRemove.contains(s.getId())));
            }

            @Override
            public J visitNewClass(J.NewClass newClass, ExecutionContext ctx) {
                if (NO_ARG_CONSTRUCTOR.matches(newClass)) {
                    Cursor parent = getCursor().getParentTreeCursor();
                    if (parent.getValue() instanceof J.VariableDeclarations.NamedVariable) {
                        String variableName = ((J.VariableDeclarations.NamedVariable) parent.getValue()).getSimpleName();
                        Cursor blockCursor = getCursor().dropParentUntil(J.Block.class::isInstance);
                        J.MethodInvocation setBackOff = findSetBackOff((J.Block) blockCursor.getValue(), variableName);
                        if (setBackOff != null && !usesLaterVariable((J.Block) blockCursor.getValue(), variableName, setBackOff)) {
                            Set<UUID> toRemove = blockCursor.getMessage("SET_BACK_OFF_TO_REMOVE", new HashSet<>());
                            toRemove.add(setBackOff.getId());
                            blockCursor.putMessage("SET_BACK_OFF_TO_REMOVE", toRemove);
                            return JavaTemplate.builder("new DefaultErrorHandler(#{any(org.springframework.util.backoff.BackOff)})")
                                    .imports(DEFAULT_ERROR_HANDLER)
                                    .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx, "spring-kafka-2.9", "spring-core-5"))
                                    .build()
                                    .apply(getCursor(), newClass.getCoordinates().replace(), setBackOff.getArguments().get(0));
                        }
                    }
                }
                return super.visitNewClass(newClass, ctx);
            }

            /**
             * Moves a handler down to its `setBackOff` call when the `BackOff` is declared between the two.
             */
            private List<Statement> declareBackOffFirst(List<Statement> statements) {
                for (int i = 0; i < statements.size(); i++) {
                    String handler = newHandlerName(statements.get(i));
                    if (handler == null) {
                        continue;
                    }
                    for (int j = i + 1; j < statements.size(); j++) {
                        List<Statement> between = statements.subList(i + 1, j);
                        if (isSetBackOff(statements.get(j), handler)) {
                            if (declaresUsedVariable(between, ((J.MethodInvocation) statements.get(j)).getArguments().get(0))) {
                                List<Statement> moved = new ArrayList<>(statements);
                                moved.add(j - 1, moved.remove(i));
                                return declareBackOffFirst(moved);
                            }
                            break;
                        }
                        if (usesName(statements.get(j), handler)) {
                            break;
                        }
                    }
                }
                return statements;
            }

            private @Nullable String newHandlerName(Statement statement) {
                if (statement instanceof J.VariableDeclarations && ((J.VariableDeclarations) statement).getVariables().size() == 1) {
                    J.VariableDeclarations.NamedVariable variable = ((J.VariableDeclarations) statement).getVariables().get(0);
                    if (variable.getInitializer() instanceof J.NewClass && NO_ARG_CONSTRUCTOR.matches(variable.getInitializer())) {
                        return variable.getSimpleName();
                    }
                }
                return null;
            }

            private boolean usesLaterVariable(J.Block block, String handler, J.MethodInvocation setBackOff) {
                List<Statement> statements = block.getStatements();
                for (int i = 0; i < statements.size(); i++) {
                    if (handler.equals(newHandlerName(statements.get(i)))) {
                        int end = statements.indexOf(setBackOff);
                        return i < end && declaresUsedVariable(statements.subList(i + 1, end), setBackOff.getArguments().get(0));
                    }
                }
                return false;
            }

            private boolean declaresUsedVariable(List<Statement> statements, Expression expression) {
                for (Statement statement : statements) {
                    if (statement instanceof J.VariableDeclarations) {
                        for (J.VariableDeclarations.NamedVariable variable : ((J.VariableDeclarations) statement).getVariables()) {
                            if (usesName(expression, variable.getSimpleName())) {
                                return true;
                            }
                        }
                    }
                }
                return false;
            }

            private boolean usesName(J tree, String name) {
                return new JavaIsoVisitor<AtomicBoolean>() {
                    @Override
                    public J.Identifier visitIdentifier(J.Identifier identifier, AtomicBoolean used) {
                        if (name.equals(identifier.getSimpleName())) {
                            used.set(true);
                        }
                        return identifier;
                    }
                }.reduce(tree, new AtomicBoolean()).get();
            }

            private boolean isSetBackOff(Statement statement, String variableName) {
                return statement instanceof J.MethodInvocation &&
                        SET_BACK_OFF.matches((J.MethodInvocation) statement) &&
                        ((J.MethodInvocation) statement).getSelect() instanceof J.Identifier &&
                        variableName.equals(((J.Identifier) ((J.MethodInvocation) statement).getSelect()).getSimpleName());
            }

            private J.MethodInvocation findSetBackOff(J.Block block, String variableName) {
                for (Statement statement : block.getStatements()) {
                    if (isSetBackOff(statement, variableName)) {
                        return (J.MethodInvocation) statement;
                    }
                }
                return null;
            }
        });
    }
}
