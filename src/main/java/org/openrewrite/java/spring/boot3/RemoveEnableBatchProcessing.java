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
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.AnnotationMatcher;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.marker.JavaProject;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.service.AnnotationService;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.TypeUtils;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

public class RemoveEnableBatchProcessing extends ScanningRecipe<Set<Optional<JavaProject>>> {

    @Getter
    final String displayName = "Remove `@EnableBatchProcessing` from Spring Boot applications";

    @Getter
    final String description = "Remove `@EnableBatchProcessing`, as in Spring Boot 3 it makes the batch auto-configuration back off, " +
            "and with it the initialization of the batch schema and the launch of jobs at startup. " +
            "It is removed from classes annotated with `@SpringBootApplication`, and, in Spring Boot 2 projects on Spring Batch 4, " +
            "from any other class, where Spring Boot 2 applied its batch auto-configuration in spite of the annotation. " +
            "An annotation with attributes is kept, so its configuration is not lost, " +
            "and so is one on a class that extends or implements a Spring Batch type, such as a `DefaultBatchConfigurer`.";

    private static final String ENABLE_BATCH_PROCESSING = "org.springframework.batch.core.configuration.annotation.EnableBatchProcessing";
    private static final AnnotationMatcher ENABLE_BATCH_PROCESSING_MATCHER = new AnnotationMatcher("@" + ENABLE_BATCH_PROCESSING);
    private static final AnnotationMatcher SPRING_BOOT_APPLICATION_MATCHER = new AnnotationMatcher("@org.springframework.boot.autoconfigure.SpringBootApplication");

    @Override
    public Set<Optional<JavaProject>> getInitialValue(ExecutionContext ctx) {
        return new HashSet<>();
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getScanner(Set<Optional<JavaProject>> bootProjects) {
        // Only projects that use Spring Boot have a batch auto-configuration to take over from the annotation
        return Preconditions.check(new UsesType<>("org.springframework.boot..*", true), new TreeVisitor<Tree, ExecutionContext>() {
            @Override
            public Tree preVisit(Tree tree, ExecutionContext ctx) {
                bootProjects.add(tree.getMarkers().findFirst(JavaProject.class));
                stopAfterPreVisit();
                return tree;
            }
        });
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor(Set<Optional<JavaProject>> bootProjects) {
        return Preconditions.check(new UsesType<>(ENABLE_BATCH_PROCESSING, true), new JavaIsoVisitor<ExecutionContext>() {
            @Override
            public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                J.ClassDeclaration cd = super.visitClassDeclaration(classDecl, ctx);
                J.Annotation enableBatchProcessing = cd.getLeadingAnnotations().stream()
                        .filter(ENABLE_BATCH_PROCESSING_MATCHER::matches).findFirst().orElse(null);
                if (enableBatchProcessing == null || !hasNoArguments(enableBatchProcessing)) {
                    return cd;
                }
                if (!service(AnnotationService.class).matches(getCursor(), SPRING_BOOT_APPLICATION_MATCHER) &&
                    !(inBootProject() && isSpringBatch4(enableBatchProcessing) && !extendsOrImplementsBatchType(cd))) {
                    return cd;
                }
                maybeRemoveImport(ENABLE_BATCH_PROCESSING);
                return cd.withLeadingAnnotations(ListUtils.map(cd.getLeadingAnnotations(), a -> a == enableBatchProcessing ? null : a));
            }

            private boolean inBootProject() {
                return bootProjects.contains(getCursor().firstEnclosingOrThrow(J.CompilationUnit.class).getMarkers().findFirst(JavaProject.class));
            }
        });
    }

    /**
     * Spring Batch 4 declares only the `modular` attribute. Spring Batch 5, which Spring Boot 3 requires,
     * added the job repository's attributes, such as `dataSourceRef`.
     */
    private static boolean isSpringBatch4(J.Annotation enableBatchProcessing) {
        JavaType.FullyQualified type = TypeUtils.asFullyQualified(enableBatchProcessing.getType());
        return type != null &&
               type.getMethods().stream().anyMatch(m -> "modular".equals(m.getName())) &&
               type.getMethods().stream().noneMatch(m -> "dataSourceRef".equals(m.getName()));
    }

    private static boolean extendsOrImplementsBatchType(J.ClassDeclaration cd) {
        JavaType.FullyQualified type = cd.getType();
        if (type == null) {
            return true;
        }
        if (type.getSupertype() != null && type.getSupertype().getFullyQualifiedName().startsWith("org.springframework.batch.")) {
            return true;
        }
        return type.getInterfaces().stream().anyMatch(i -> i.getFullyQualifiedName().startsWith("org.springframework.batch."));
    }

    private static boolean hasNoArguments(J.Annotation annotation) {
        return annotation.getArguments() == null || annotation.getArguments().stream().allMatch(J.Empty.class::isInstance);
    }
}
