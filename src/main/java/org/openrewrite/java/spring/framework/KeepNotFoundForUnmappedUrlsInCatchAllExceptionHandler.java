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
import org.jspecify.annotations.Nullable;
import org.openrewrite.*;
import org.openrewrite.java.AnnotationMatcher;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.marker.JavaSourceSet;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.service.AnnotationService;
import org.openrewrite.java.tree.*;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

public class KeepNotFoundForUnmappedUrlsInCatchAllExceptionHandler extends Recipe {

    private static final String EXCEPTION_HANDLER = "org.springframework.web.bind.annotation.ExceptionHandler";
    private static final String NO_RESOURCE_FOUND_EXCEPTION = "org.springframework.web.servlet.resource.NoResourceFoundException";
    private static final String RESPONSE_ENTITY_EXCEPTION_HANDLER = "org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler";
    private static final String DISPATCHER_SERVLET = "org.springframework.web.servlet.DispatcherServlet";
    private static final String METHOD_NAME = "rethrowNoResourceFoundException";

    private static final AnnotationMatcher EXCEPTION_HANDLER_MATCHER = new AnnotationMatcher("@" + EXCEPTION_HANDLER);
    private static final List<AnnotationMatcher> CONTROLLER_ADVICE = Arrays.asList(
            new AnnotationMatcher("@org.springframework.web.bind.annotation.ControllerAdvice"),
            new AnnotationMatcher("@org.springframework.web.bind.annotation.RestControllerAdvice"));

    // Exceptions that `NoResourceFoundException` is assignable to, so a handler for one of them catches it
    private static final List<String> CATCH_ALL = Arrays.asList(
            "java.lang.Throwable", "java.lang.Exception", "jakarta.servlet.ServletException", "javax.servlet.ServletException");

    @Getter
    final String displayName = "Keep the 404 for unmapped URLs in a catch-all `@ExceptionHandler`";

    @Getter
    final String description = "Since Spring Framework 6.1 a request for a URL that no controller or static resource maps raises " +
            "`NoResourceFoundException` rather than sending a 404. An `@ExceptionHandler` for `Exception` or `Throwable` in a " +
            "`@ControllerAdvice` now handles it, so the 404 becomes whatever that handler answers, often a 400 or a 500. " +
            "This recipe adds an `@ExceptionHandler(NoResourceFoundException.class)` method that rethrows the exception, " +
            "which hands it back to Spring MVC to answer with a 404 as before. " +
            "Advice that extends `ResponseEntityExceptionHandler`, which handles `NoResourceFoundException` itself, is left unchanged.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(new UsesType<>(EXCEPTION_HANDLER, false), new JavaIsoVisitor<ExecutionContext>() {
            @Override
            public @Nullable J visit(@Nullable Tree tree, ExecutionContext ctx) {
                if (tree instanceof JavaSourceFile && (!(tree instanceof J.CompilationUnit) || !usesSpringMvc((J.CompilationUnit) tree))) {
                    return (J) tree;
                }
                return super.visit(tree, ctx);
            }

            @Override
            public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                J.ClassDeclaration cd = super.visitClassDeclaration(classDecl, ctx);
                if (!isControllerAdvice(cd) || TypeUtils.isAssignableTo(RESPONSE_ENTITY_EXCEPTION_HANDLER, cd.getType()) ||
                    !hasCatchAllHandler(cd) || handlesNoResourceFound(cd) || declaresMethodNamed(cd)) {
                    return cd;
                }
                maybeAddImport(NO_RESOURCE_FOUND_EXCEPTION);
                maybeAddImport(EXCEPTION_HANDLER);
                return JavaTemplate.builder(
                                "@ExceptionHandler(NoResourceFoundException.class)\n" +
                                "public void " + METHOD_NAME + "(NoResourceFoundException ex) throws NoResourceFoundException {\n" +
                                "    // Spring MVC answers an unmapped URL with a 404, which the catch-all handler would replace\n" +
                                "    throw ex;\n" +
                                "}")
                        .imports(EXCEPTION_HANDLER, NO_RESOURCE_FOUND_EXCEPTION)
                        .javaParser(JavaParser.fromJavaVersion()
                                .classpathFromResources(ctx, "spring-web-6", "jakarta.servlet-api-6")
                                .dependsOn("package org.springframework.web.servlet.resource;\n" +
                                           "public class NoResourceFoundException extends jakarta.servlet.ServletException {}"))
                        .build()
                        .apply(updateCursor(cd), cd.getBody().getCoordinates().lastStatement());
            }

            private boolean isControllerAdvice(J.ClassDeclaration cd) {
                AnnotationService annotations = service(AnnotationService.class);
                Cursor cursor = new Cursor(getCursor().getParentOrThrow(), cd);
                return CONTROLLER_ADVICE.stream().anyMatch(matcher -> annotations.matches(cursor, matcher));
            }

            private boolean hasCatchAllHandler(J.ClassDeclaration cd) {
                return exceptionHandlers(cd).anyMatch(handled -> CATCH_ALL.stream().anyMatch(fqn -> TypeUtils.isOfClassType(handled, fqn)));
            }

            private boolean handlesNoResourceFound(J.ClassDeclaration cd) {
                return exceptionHandlers(cd).anyMatch(handled -> TypeUtils.isOfClassType(handled, NO_RESOURCE_FOUND_EXCEPTION));
            }

            private boolean declaresMethodNamed(J.ClassDeclaration cd) {
                return cd.getBody().getStatements().stream()
                        .anyMatch(s -> s instanceof J.MethodDeclaration && METHOD_NAME.equals(((J.MethodDeclaration) s).getSimpleName()));
            }
        });
    }

    private static boolean usesSpringMvc(J.CompilationUnit cu) {
        // A WebFlux application has no `NoResourceFoundException` of Spring MVC to import
        Optional<JavaSourceSet> sourceSet = cu.getMarkers().findFirst(JavaSourceSet.class);
        return !sourceSet.isPresent() || sourceSet.get().getClasspath().isEmpty() ||
               sourceSet.get().getClasspath().stream().anyMatch(type -> DISPATCHER_SERVLET.equals(type.getFullyQualifiedName()));
    }

    /**
     * The exception types each `@ExceptionHandler` method of the class handles: its annotation's classes, or else
     * its exception parameters.
     */
    private static Stream<JavaType> exceptionHandlers(J.ClassDeclaration cd) {
        return cd.getBody().getStatements().stream()
                .filter(J.MethodDeclaration.class::isInstance)
                .map(J.MethodDeclaration.class::cast)
                .flatMap(md -> md.getLeadingAnnotations().stream()
                        .filter(EXCEPTION_HANDLER_MATCHER::matches)
                        .flatMap(annotation -> {
                            List<Expression> arguments = annotation.getArguments();
                            if (arguments == null || arguments.isEmpty() || arguments.get(0) instanceof J.Empty) {
                                return md.getParameters().stream()
                                        .filter(J.VariableDeclarations.class::isInstance)
                                        .map(p -> ((J.VariableDeclarations) p).getType())
                                        .filter(t -> TypeUtils.isAssignableTo("java.lang.Throwable", t));
                            }
                            return arguments.stream().flatMap(KeepNotFoundForUnmappedUrlsInCatchAllExceptionHandler::classLiterals);
                        }));
    }

    private static Stream<JavaType> classLiterals(Expression argument) {
        if (argument instanceof J.Assignment) {
            J.Assignment assignment = (J.Assignment) argument;
            String name = assignment.getVariable() instanceof J.Identifier ? ((J.Identifier) assignment.getVariable()).getSimpleName() : "";
            return "value".equals(name) || "exception".equals(name) ? classLiterals(assignment.getAssignment()) : Stream.empty();
        }
        if (argument instanceof J.NewArray && ((J.NewArray) argument).getInitializer() != null) {
            return ((J.NewArray) argument).getInitializer().stream().flatMap(KeepNotFoundForUnmappedUrlsInCatchAllExceptionHandler::classLiterals);
        }
        if (argument instanceof J.FieldAccess && "class".equals(((J.FieldAccess) argument).getSimpleName())) {
            JavaType target = ((J.FieldAccess) argument).getTarget().getType();
            return target == null ? Stream.empty() : Stream.of(target);
        }
        return Stream.empty();
    }
}
