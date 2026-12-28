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
package org.openrewrite.java.spring.search;

import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jspecify.annotations.Nullable;
import org.openrewrite.ExecutionContext;
import org.openrewrite.ScanningRecipe;
import org.openrewrite.SourceFile;
import org.openrewrite.TreeVisitor;
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.spring.table.ConfigurationPropertiesTable;
import org.openrewrite.java.tree.Expression;
import org.openrewrite.java.tree.Flag;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.TypeUtils;
import org.openrewrite.marker.SearchResult;

import java.util.HashMap;
import java.util.Map;

import static java.util.Objects.requireNonNull;

@EqualsAndHashCode(callSuper = false)
@Value
public class FindConfigurationProperties extends ScanningRecipe<Map<String, String>> {

    transient ConfigurationPropertiesTable configProperties = new ConfigurationPropertiesTable(this);

    String displayName = "Find Spring `@ConfigurationProperties`";

    String description = "Find all classes annotated with `@ConfigurationProperties` and extract their prefix values. " +
            "This is useful for discovering all externalized configuration properties in Spring Boot applications.";

    @Override
    public Map<String, String> getInitialValue(ExecutionContext ctx) {
        return new HashMap<>();
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getScanner(Map<String, String> constants) {
        return new JavaIsoVisitor<ExecutionContext>() {
            @Override
            public J.VariableDeclarations.NamedVariable visitVariable(J.VariableDeclarations.NamedVariable variable, ExecutionContext ctx) {
                JavaType.Variable field = variable.getVariableType();
                if (field != null && field.hasFlags(Flag.Static, Flag.Final) && variable.getInitializer() instanceof J.Literal) {
                    String name = constantName(field.getOwner(), field.getName());
                    Object value = ((J.Literal) variable.getInitializer()).getValue();
                    if (name != null && value instanceof String) {
                        constants.put(name, (String) value);
                    }
                }
                return super.visitVariable(variable, ctx);
            }
        };
    }

    private static @Nullable String constantName(@Nullable JavaType owner, String field) {
        JavaType.FullyQualified type = TypeUtils.asFullyQualified(owner);
        return type == null ? null : type.getFullyQualifiedName() + "." + field;
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor(Map<String, String> constants) {
        return new JavaIsoVisitor<ExecutionContext>() {
            @Override
            public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                J.ClassDeclaration c = super.visitClassDeclaration(classDecl, ctx);

                for (J.Annotation annotation : classDecl.getLeadingAnnotations()) {
                    if (TypeUtils.isOfClassType(annotation.getType(), "org.springframework.boot.context.properties.ConfigurationProperties")) {
                        PrefixInfo prefixInfo = extractPrefix(annotation, classDecl);
                        String classType = requireNonNull(classDecl.getType()).getFullyQualifiedName();
                        String sourcePath = getCursor().firstEnclosingOrThrow(SourceFile.class).getSourcePath().toString();

                        configProperties.insertRow(ctx, new ConfigurationPropertiesTable.Row(
                                sourcePath,
                                classType,
                                prefixInfo.value
                        ));

                        String marker = describe(prefixInfo);
                        c = c.withLeadingAnnotations(ListUtils.map(c.getLeadingAnnotations(),
                                a -> a == annotation ? SearchResult.found(a, marker) : a));
                        break;
                    }
                }

                return c;
            }

            private String describe(PrefixInfo prefixInfo) {
                if (prefixInfo.value.isEmpty()) {
                    return prefixInfo.isConstant ?
                            "This class reads the properties under the prefix in `" + prefixInfo.source + "`." :
                            "This class reads configuration properties.";
                }
                return "This class reads the properties under `" + prefixInfo.value + "`" +
                        (prefixInfo.isConstant ? ", the value of `" + prefixInfo.source + "`." : ".");
            }

            @RequiredArgsConstructor(access = AccessLevel.PACKAGE)
            class PrefixInfo {
                final String value;
                final String source;
                final boolean isConstant;
            }

            private PrefixInfo extractPrefix(J.Annotation annotation, J.ClassDeclaration classDecl) {
                if (annotation.getArguments() == null || annotation.getArguments().isEmpty()) {
                    return new PrefixInfo("", "", false);
                }

                for (Expression arg : annotation.getArguments()) {
                    if (arg instanceof J.Literal) {
                        // Handle @ConfigurationProperties("prefix")
                        Object value = ((J.Literal) arg).getValue();
                        String prefix = value != null ? value.toString() : "";
                        return new PrefixInfo(prefix, prefix, false);
                    }
                    if (arg instanceof J.Identifier) {
                        // Handle @ConfigurationProperties(PREFIX)
                        return resolveFieldValue((J.Identifier) arg, classDecl);
                    }
                    if (arg instanceof J.FieldAccess) {
                        // Handle @ConfigurationProperties(SomeClass.PREFIX)
                        return resolveFieldAccessValue((J.FieldAccess) arg);
                    }
                    if (arg instanceof J.Assignment) {
                        // Handle @ConfigurationProperties(value = "prefix") or @ConfigurationProperties(prefix = "prefix")
                        J.Assignment assignment = (J.Assignment) arg;
                        if (assignment.getVariable() instanceof J.Identifier) {
                            String paramName = ((J.Identifier) assignment.getVariable()).getSimpleName();
                            if ("value".equals(paramName) || "prefix".equals(paramName)) {
                                Expression assignmentValue = assignment.getAssignment();
                                if (assignmentValue instanceof J.Literal) {
                                    Object value = ((J.Literal) assignmentValue).getValue();
                                    String prefix = value != null ? value.toString() : "";
                                    return new PrefixInfo(prefix, prefix, false);
                                }
                                if (assignmentValue instanceof J.Identifier) {
                                    return resolveFieldValue((J.Identifier) assignmentValue, classDecl);
                                }
                                if (assignmentValue instanceof J.FieldAccess) {
                                    return resolveFieldAccessValue((J.FieldAccess) assignmentValue);
                                }
                            }
                        }
                    }
                }

                return new PrefixInfo("", "", false);
            }

            private PrefixInfo resolveFieldValue(J.Identifier identifier, J.ClassDeclaration classDecl) {
                String fieldName = identifier.getSimpleName();

                // Look for the field in the class
                for (J statement : classDecl.getBody().getStatements()) {
                    if (statement instanceof J.VariableDeclarations) {
                        J.VariableDeclarations varDecls = (J.VariableDeclarations) statement;
                        for (J.VariableDeclarations.NamedVariable variable : varDecls.getVariables()) {
                            if (fieldName.equals(variable.getSimpleName()) && variable.getInitializer() instanceof J.Literal) {
                                Object value = ((J.Literal) variable.getInitializer()).getValue();
                                String prefix = value != null ? value.toString() : "";
                                return new PrefixInfo(prefix, fieldName, true);
                            }
                        }
                    }
                }

                return resolveConstant(identifier, null);
            }

            private PrefixInfo resolveFieldAccessValue(J.FieldAccess fieldAccess) {
                return resolveConstant(fieldAccess.getName(), fieldAccess.getTarget().getType());
            }

            private PrefixInfo resolveConstant(J.Identifier name, @Nullable JavaType target) {
                JavaType owner = name.getFieldType() == null ? target : name.getFieldType().getOwner();
                // The value of a constant in a compiled class is not known
                String value = constants.getOrDefault(constantName(owner, name.getSimpleName()), "");
                return new PrefixInfo(value, name.getSimpleName(), true);
            }
        };
    }
}
