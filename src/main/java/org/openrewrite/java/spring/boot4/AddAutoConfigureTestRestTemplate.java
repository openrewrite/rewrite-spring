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
package org.openrewrite.java.spring.boot4;

import lombok.Getter;
import org.jspecify.annotations.Nullable;
import org.openrewrite.*;
import org.openrewrite.java.*;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.service.AnnotationService;
import org.openrewrite.java.tree.*;
import org.openrewrite.marker.SearchResult;

import java.util.HashSet;
import java.util.Set;

import static java.util.Comparator.comparing;

public class AddAutoConfigureTestRestTemplate extends ScanningRecipe<Set<String>> {

    private static final String SIMPLE_NAME = "AutoConfigureTestRestTemplate";
    private static final String FULLY_QUALIFIED = "org.springframework.boot.resttestclient.autoconfigure." + SIMPLE_NAME;
    private static final String TEST_REST_TEMPLATE_NEW = "org.springframework.boot.resttestclient.TestRestTemplate";
    private static final String TEST_REST_TEMPLATE_OLD = "org.springframework.boot.test.web.client.TestRestTemplate";

    private static final AnnotationMatcher AUTO_CONFIGURE_TEST_REST_TEMPLATE = new AnnotationMatcher("@" + FULLY_QUALIFIED, true);
    private static final AnnotationMatcher SPRING_BOOT_TEST = new AnnotationMatcher("@org.springframework.boot.test.context.SpringBootTest", true);

    @Getter
    final String displayName = "Add `@AutoConfigureTestRestTemplate` if necessary";

    @Getter
    final String description = "Adds `@AutoConfigureTestRestTemplate` to test classes annotated with " +
            "`@SpringBootTest` that use `TestRestTemplate`, directly or through a type that uses it, such as an injected " +
            "test helper or a base class, since this bean is no longer auto-configured as described " +
            "in the [Spring Boot 4 migration guide](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide#using-webclient-or-testresttemplate-and-springboottest).";

    @Override
    public Set<String> getInitialValue(ExecutionContext ctx) {
        return new HashSet<>();
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getScanner(Set<String> fullyQualifiedNames) {
        return Preconditions.check(usesTestRestTemplate(), new JavaIsoVisitor<ExecutionContext>() {
            @Override
            public J.Identifier visitIdentifier(J.Identifier identifier, ExecutionContext ctx) {
                if (TypeUtils.isOfClassType(identifier.getType(), TEST_REST_TEMPLATE_NEW) ||
                        TypeUtils.isOfClassType(identifier.getType(), TEST_REST_TEMPLATE_OLD)) {
                    Cursor classCursor = getCursor().dropParentUntil(it -> it instanceof J.ClassDeclaration || it == Cursor.ROOT_VALUE);
                    JavaType.FullyQualified classType = classCursor.getValue() instanceof J.ClassDeclaration ?
                            ((J.ClassDeclaration) classCursor.getValue()).getType() : null;
                    // A @SpringBootTest class gets the annotation itself, so it does not make its users need it
                    if (classType != null && !service(AnnotationService.class).matches(classCursor, SPRING_BOOT_TEST)) {
                        fullyQualifiedNames.add(classType.getFullyQualifiedName());
                    }
                }
                return super.visitIdentifier(identifier, ctx);
            }
        });
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor(Set<String> fullyQualifiedNames) {
        return Preconditions.check(
                Preconditions.or(usesTestRestTemplate(), usesAnyOf(fullyQualifiedNames)),
                new JavaIsoVisitor<ExecutionContext>() {
                    @Override
                    public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                        J.ClassDeclaration cd = super.visitClassDeclaration(classDecl, ctx);

                        AnnotationService annotationService = service(AnnotationService.class);
                        JavaSourceFile sourceFile = getCursor().firstEnclosingOrThrow(JavaSourceFile.class);
                        if (annotationService.matches(getCursor(), SPRING_BOOT_TEST) &&
                                !annotationService.matches(getCursor(), AUTO_CONFIGURE_TEST_REST_TEMPLATE) &&
                                (usesTestRestTemplate().visit(sourceFile, ctx) != sourceFile || injectsOrExtends(cd, fullyQualifiedNames))) {
                            maybeAddImport(FULLY_QUALIFIED);
                            return JavaTemplate.builder("@" + SIMPLE_NAME)
                                    .imports(FULLY_QUALIFIED)
                                    .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx, "spring-boot-resttestclient-4"))
                                    .build()
                                    .apply(updateCursor(cd), cd.getCoordinates().addAnnotation(comparing(J.Annotation::getSimpleName)));
                        }

                        return cd;
                    }
                });
    }

    private static TreeVisitor<?, ExecutionContext> usesTestRestTemplate() {
        return Preconditions.or(
                new UsesType<>(TEST_REST_TEMPLATE_NEW, true),
                new UsesType<>(TEST_REST_TEMPLATE_OLD, true));
    }

    private static TreeVisitor<?, ExecutionContext> usesAnyOf(Set<String> fullyQualifiedNames) {
        return new TreeVisitor<Tree, ExecutionContext>() {
            @Override
            public @Nullable Tree visit(@Nullable Tree tree, ExecutionContext ctx) {
                if (tree instanceof JavaSourceFile) {
                    for (JavaType type : ((JavaSourceFile) tree).getTypesInUse().getTypesInUse()) {
                        if (isOrExtendsOneOf(TypeUtils.asFullyQualified(type), fullyQualifiedNames)) {
                            return SearchResult.found(tree);
                        }
                    }
                }
                return tree;
            }
        };
    }

    private static boolean injectsOrExtends(J.ClassDeclaration classDecl, Set<String> fullyQualifiedNames) {
        if (classDecl.getType() != null && isOrExtendsOneOf(classDecl.getType().getSupertype(), fullyQualifiedNames)) {
            return true;
        }
        for (Statement statement : classDecl.getBody().getStatements()) {
            if (isOfOneOf(statement, fullyQualifiedNames)) {
                return true;
            }
            if (statement instanceof J.MethodDeclaration) {
                for (Statement parameter : ((J.MethodDeclaration) statement).getParameters()) {
                    if (isOfOneOf(parameter, fullyQualifiedNames)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean isOrExtendsOneOf(JavaType.@Nullable FullyQualified type, Set<String> fullyQualifiedNames) {
        for (JavaType.FullyQualified t = type; t != null; t = t.getSupertype()) {
            if (fullyQualifiedNames.contains(t.getFullyQualifiedName())) {
                return true;
            }
        }
        return false;
    }

    private static boolean isOfOneOf(Statement statement, Set<String> fullyQualifiedNames) {
        if (statement instanceof J.VariableDeclarations) {
            return isOrExtendsOneOf(TypeUtils.asFullyQualified(((J.VariableDeclarations) statement).getType()), fullyQualifiedNames);
        }
        return false;
    }
}
