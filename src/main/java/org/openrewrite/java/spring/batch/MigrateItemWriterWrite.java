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
package org.openrewrite.java.spring.batch;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.openrewrite.*;
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.DeclaresMethod;
import org.openrewrite.java.search.SemanticallyEqual;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.service.AnnotationService;
import org.openrewrite.java.spring.internal.NamedTypes;
import org.openrewrite.java.tree.*;
import org.openrewrite.marker.Markers;

import java.util.List;
import java.util.stream.Stream;

import static java.util.Collections.emptyList;
import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.joining;

public class MigrateItemWriterWrite extends Recipe {

    @Getter
    final String displayName = "Migrate `ItemWriter`";

    @Getter
    final String description = "In `ItemWriter` the signature of the `write()` method has changed in Spring Batch 5.x.";

    private static final String CHUNK_FQN = "org.springframework.batch.item.Chunk";
    private static final MethodMatcher ITEM_WRITER_MATCHER = new MethodMatcher("org.springframework.batch.item.ItemWriter write(java.util.List)", true);

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(
                Preconditions.or(new DeclaresMethod<>(ITEM_WRITER_MATCHER), new UsesMethod<>(ITEM_WRITER_MATCHER)),
                new JavaIsoVisitor<ExecutionContext>() {

                    @Override
                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                        J.MethodInvocation mi = super.visitMethodInvocation(method, ctx);
                        if (!ITEM_WRITER_MATCHER.matches(mi) || mi.getSelect() == null) {
                            return mi;
                        }
                        Expression arg = mi.getArguments().get(0);
                        if (TypeUtils.isAssignableTo(CHUNK_FQN, arg.getType())) {
                            return mi;
                        }
                        // Skip if the argument is the parameter of the enclosing ItemWriter.write(List) declaration —
                        // that case is handled by the parameter type migration below; wrapping here would force the
                        // body to round-trip through .getItems() instead of just passing the migrated Chunk through.
                        if (arg instanceof J.Identifier && isEnclosingWriteParameter((J.Identifier) arg)) {
                            return mi;
                        }
                        maybeAddImport(CHUNK_FQN);
                        return JavaTemplate.builder("#{any(org.springframework.batch.item.ItemWriter)}.write(new Chunk<>(#{any(java.util.List)}))")
                                .imports(CHUNK_FQN)
                                .javaParser(JavaParser.fromJavaVersion()
                                        .classpathFromResources(ctx, "spring-batch-core-5.1.+", "spring-batch-infrastructure-5.1.+"))
                                .build()
                                .apply(getCursor(), mi.getCoordinates().replace(), mi.getSelect(), arg);
                    }

                    private boolean isEnclosingWriteParameter(J.Identifier ident) {
                        if (ident.getFieldType() == null) {
                            return false;
                        }
                        Cursor c = getCursor();
                        while (c != null) {
                            if (c.getValue() instanceof J.MethodDeclaration) {
                                J.MethodDeclaration md = c.getValue();
                                if (!ITEM_WRITER_MATCHER.matches(md.getMethodType())) {
                                    return false;
                                }
                                J.VariableDeclarations param = (J.VariableDeclarations) md.getParameters().get(0);
                                return SemanticallyEqual.areEqual(ident, param.getVariables().get(0).getName());
                            }
                            c = c.getParent();
                        }
                        return false;
                    }

                    @Override
                    public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration method, ExecutionContext ctx) {
                        J.MethodDeclaration m = super.visitMethodDeclaration(method, ctx);

                        if (!ITEM_WRITER_MATCHER.matches(method.getMethodType())) {
                            return m;
                        }

                        J.VariableDeclarations parameter = (J.VariableDeclarations) m.getParameters().get(0);
                        if (!(parameter.getTypeExpression() instanceof J.ParameterizedType) ||
                                ((J.ParameterizedType) parameter.getTypeExpression()).getTypeParameters() == null) {
                            return m;
                        }
                        String chunkTypeParameter = ((J.ParameterizedType) parameter.getTypeExpression()).getTypeParameters().get(0).toString();
                        String paramName = parameter.getVariables().get(0).getSimpleName();

                        // @Override may or may not already be present

                        String annotationsWithOverride = Stream.concat(
                                service(AnnotationService.class)
                                        .getAllAnnotations(getCursor()).stream()
                                        .map(it -> it.print(getCursor())),
                                Stream.of("@Override"))
                                .distinct()
                                .collect(joining("\n"));

                        m = (J.MethodDeclaration) new UpdateListMethodInvocations(parameter.getVariables().get(0).getName()).visit(m, ctx, getCursor().getParentTreeCursor());
                        updateCursor(m);

                        JContainer<NameTree> declaredThrows = m.getPadding().getThrows();

                        // Should be able to replace just the parameters and have usages of those parameters get their types
                        // updated automatically. Since parameters usages do not have their type updated, must replace the whole
                        // method to ensure that type info is accurate / List import can potentially be removed
                        // See: https://github.com/openrewrite/rewrite/issues/2819

                        m = JavaTemplate.builder("#{}\n #{} void write(#{} Chunk<#{}> #{}) #{}")
                                .contextSensitive()
                                .javaParser(JavaParser.fromJavaVersion()
                                        .classpathFromResources(ctx, "spring-batch-core-5.1.+", "spring-batch-infrastructure-5.1.+"))
                                .imports("org.springframework.batch.item.Chunk")
                                // the method's own annotations, parameter and body are printed into the template
                                .imports(NamedTypes.in(m))
                                .build()
                                .apply(
                                        getCursor(),
                                        m.getCoordinates().replace(),
                                        annotationsWithOverride,
                                        m.getModifiers().stream()
                                                .map(J.Modifier::toString)
                                                .collect(joining(" ")),
                                        Stream.concat(parameter.getLeadingAnnotations().stream(), parameter.getModifiers().stream())
                                                .map(it -> it.printTrimmed(getCursor()))
                                                .collect(joining(" ")),
                                        chunkTypeParameter,
                                        paramName,
                                        m.getBody() == null ? ";" : m.getBody().print(getCursor()));

                        maybeRemoveImport("java.util.List");
                        maybeAddImport("org.springframework.batch.item.Chunk");

                        return m.getPadding().withThrows(declaredThrows);
                    }
                });
    }

    @RequiredArgsConstructor
    private static class UpdateListMethodInvocations extends JavaIsoVisitor<ExecutionContext> {
        private static final String ITERABLE_FQN = "java.lang.Iterable";
        private static final String GET_ITEMS_METHOD = "getItems";
        private final J.Identifier parameter;

        private static final MethodMatcher COLLECTION_MATCHER = new MethodMatcher("java.util.Collection *(..)", true);
        private static final MethodMatcher LIST_MATCHER = new MethodMatcher("java.util.List *(..)", true);

        @Override
        public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
            J.MethodInvocation mi = super.visitMethodInvocation(method, ctx);
            if ((COLLECTION_MATCHER.matches(mi) || LIST_MATCHER.matches(mi)) && isParameter(mi.getSelect())) {
                // No need to take care of typing here, since it's going to be printed and parsed on the JavaTemplate later on.
                mi = mi.withSelect(newGetItemsMethodInvocation(requireNonNull(mi.getPadding().getSelect())));

            }
            if (!ITEM_WRITER_MATCHER.matches(mi) && mi.getMethodType() != null) {
                List<JavaType> parameterTypes = mi.getMethodType().getParameterTypes();
                mi = mi.withArguments(ListUtils.map(mi.getArguments(), (i, e) -> {
                    if (isParameter(e)) {
                        JavaType type = parameterTypes.size() > i ?
                                parameterTypes.get(i) :
                                parameterTypes.get(parameterTypes.size() - 1);

                        if (notAssignableFromChunk(type)) {
                            return newGetItemsMethodInvocation(
                                    new JRightPadded<>(e, Space.EMPTY, Markers.EMPTY)
                            );
                        }
                    }
                    return e;
                }));
            }
            return mi;
        }

        @Override
        public J.VariableDeclarations.NamedVariable visitVariable(J.VariableDeclarations.NamedVariable variable, ExecutionContext ctx) {
            J.VariableDeclarations.NamedVariable var = super.visitVariable(variable, ctx);

            if (notAssignableFromChunk(var) && isParameter(var.getInitializer())) {
                var = var.withInitializer(newGetItemsMethodInvocation(
                        new JRightPadded<>(var.getInitializer(), Space.EMPTY, Markers.EMPTY)
                ));
            }
            return var;
        }

        @Override
        public J.Assignment visitAssignment(J.Assignment assignment, ExecutionContext ctx) {
            J.Assignment a = super.visitAssignment(assignment, ctx);
            if (notAssignableFromChunk(a.getVariable().getType()) && isParameter(a.getAssignment())) {
                a = a.withAssignment(newGetItemsMethodInvocation(
                        new JRightPadded<>(a.getAssignment(), Space.EMPTY, Markers.EMPTY)
                ));
            }
            return a;
        }

        private boolean notAssignableFromChunk(J.VariableDeclarations.NamedVariable var) {
            return var.getVariableType() != null && notAssignableFromChunk(var.getVariableType().getType());
        }

        private boolean notAssignableFromChunk(@Nullable JavaType type) {
            // Iterable is the only common type between List and Chunk
            return !TypeUtils.isOfClassType(type, ITERABLE_FQN);
        }

        private boolean isParameter(@Nullable Expression maybeParameter) {
            return maybeParameter instanceof J.Identifier &&
                    SemanticallyEqual.areEqual(maybeParameter, parameter);
        }

        private static J.MethodInvocation newGetItemsMethodInvocation(JRightPadded<Expression> select) {
            return new J.MethodInvocation(
                    Tree.randomId(), Space.EMPTY, Markers.EMPTY,
                    select, null,
                    newGetItemsIdentifier(),
                    JContainer.empty(),
                    null
            );
        }

        private static J.Identifier newGetItemsIdentifier() {
            return new J.Identifier(
                    Tree.randomId(),
                    Space.EMPTY, Markers.EMPTY, emptyList(),
                    GET_ITEMS_METHOD,
                    null, null);
        }
    }
}
