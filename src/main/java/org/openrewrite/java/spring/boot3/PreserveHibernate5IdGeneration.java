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
package org.openrewrite.java.spring.boot3;

import lombok.Getter;
import org.jspecify.annotations.Nullable;
import org.openrewrite.*;
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.AnnotationMatcher;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.spring.AddSpringProperty;
import org.openrewrite.java.spring.SpringConfigFiles;
import org.openrewrite.marker.SourceSet;
import org.openrewrite.java.tree.*;
import org.openrewrite.properties.search.FindProperties;
import org.openrewrite.properties.tree.Properties;
import org.openrewrite.yaml.search.FindProperty;
import org.openrewrite.yaml.tree.Yaml;

import java.nio.file.Path;
import java.util.*;

public class PreserveHibernate5IdGeneration extends ScanningRecipe<PreserveHibernate5IdGeneration.Accumulator> {

    private static final String NAMING_STRATEGY = "spring.jpa.properties.hibernate.id.db_structure_naming_strategy";
    private static final List<String> NEW_GENERATOR_MAPPINGS = Arrays.asList(
            "spring.jpa.hibernate.use-new-id-generator-mappings",
            "spring.jpa.properties.hibernate.id.new_generator_mappings");
    private static final List<String> DATABASE_KEYS = Arrays.asList(
            "spring.datasource.url",
            "spring.datasource.driver-class-name",
            "spring.jpa.database",
            "spring.jpa.database-platform",
            "spring.jpa.properties.hibernate.dialect");
    private static final AnnotationMatcher GENERATED_VALUE_JAVAX = new AnnotationMatcher("@javax.persistence.GeneratedValue");
    private static final AnnotationMatcher GENERATED_VALUE_JAKARTA = new AnnotationMatcher("@jakarta.persistence.GeneratedValue");

    // Databases on which Hibernate 5's "native" generator, used for `AUTO` with the new generator mappings off, was
    // `identity`. On PostgreSQL, Oracle and CockroachDB it was a `hibernate_sequence` with an increment of 1.
    private static final List<String> IDENTITY_DATABASES = Arrays.asList(
            "mysql", "mariadb", "h2", "hsql", "sqlserver", "sql_server", "db2", "derby", "sybase");
    private static final List<String> SEQUENCE_DATABASES = Arrays.asList(
            "postgres", "oracle", "cockroach");
    private static final List<String> JDBC_WRAPPERS = Arrays.asList("p6spy", "log4jdbc", "tracing", "otel");

    @Getter
    final String displayName = "Preserve Hibernate 5 id generation for `GenerationType.AUTO`";

    @Getter
    final String description = "Hibernate 6 generates the ids of `@GeneratedValue` without a named generator from " +
            "a sequence per entity, `<entity>_seq`, with an increment of 50. Hibernate 5 under Spring Boot 2 used one " +
            "`hibernate_sequence` with an increment of 1, or the database's identity columns when " +
            "`spring.jpa.hibernate.use-new-id-generator-mappings` was `false`. On a database that already has rows, " +
            "the new sequences start at 1 and collide with existing ids. This sets " +
            "`spring.jpa.properties.hibernate.id.db_structure_naming_strategy` to `legacy`, which keeps " +
            "`hibernate_sequence` with an increment of 1. Where the new generator mappings were off on a database " +
            "whose native generator is identity columns, such as MySQL, MariaDB or H2, it changes `AUTO` to " +
            "`IDENTITY` instead. Where the database can't be told from the configuration, it changes nothing.";

    public static class Accumulator {
        final SpringConfigFiles configFiles = new SpringConfigFiles();
        final Map<Path, Map<String, String>> configValues = new HashMap<>();
        final Set<Path> inSourceSet = new HashSet<>();
        boolean implicitGenerator;
        @Nullable
        Decision decision;
    }

    enum Decision {
        NONE, LEGACY_NAMING, IDENTITY
    }

    @Override
    public Accumulator getInitialValue(ExecutionContext ctx) {
        return new Accumulator();
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getScanner(Accumulator acc) {
        TreeVisitor<?, ExecutionContext> configScanner = acc.configFiles.getScanner();
        return new TreeVisitor<Tree, ExecutionContext>() {
            @Override
            public @Nullable Tree visit(@Nullable Tree tree, ExecutionContext ctx) {
                if (!(tree instanceof SourceFile)) {
                    return tree;
                }
                configScanner.visit(tree, ctx);
                if (tree instanceof Properties.File || tree instanceof Yaml.Documents) {
                    Map<String, String> values = new HashMap<>();
                    List<String> keys = new ArrayList<>(DATABASE_KEYS);
                    keys.addAll(NEW_GENERATOR_MAPPINGS);
                    keys.add(NAMING_STRATEGY);
                    for (String key : keys) {
                        String value = value((SourceFile) tree, key);
                        if (value != null) {
                            values.put(key, value);
                        }
                    }
                    if (!values.isEmpty()) {
                        Path path = ((SourceFile) tree).getSourcePath();
                        acc.configValues.put(path, values);
                        if (((SourceFile) tree).getMarkers().findFirst(SourceSet.class).isPresent()) {
                            acc.inSourceSet.add(path);
                        }
                    }
                } else if (tree instanceof JavaSourceFile && !acc.implicitGenerator) {
                    new JavaIsoVisitor<ExecutionContext>() {
                        @Override
                        public J.Annotation visitAnnotation(J.Annotation annotation, ExecutionContext ctx) {
                            if (isImplicit(annotation, getCursor(), false)) {
                                acc.implicitGenerator = true;
                            }
                            return annotation;
                        }
                    }.visit(tree, ctx);
                }
                return tree;
            }
        };
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor(Accumulator acc) {
        return new TreeVisitor<Tree, ExecutionContext>() {
            @Override
            public @Nullable Tree visit(@Nullable Tree tree, ExecutionContext ctx) {
                if (!acc.implicitGenerator || !(tree instanceof SourceFile)) {
                    return tree;
                }
                Decision decision = decide(acc);
                if (decision == Decision.LEGACY_NAMING &&
                    (tree instanceof Properties.File || tree instanceof Yaml.Documents) &&
                    isMainConfig(acc, ((SourceFile) tree).getSourcePath(),
                            ((SourceFile) tree).getMarkers().findFirst(SourceSet.class).isPresent())) {
                    return new AddSpringProperty(NAMING_STRATEGY, "legacy",
                            "Keep the single hibernate_sequence with an increment of 1 that Hibernate 5 used", null)
                            .getVisitor().visit(tree, ctx);
                }
                if (decision == Decision.IDENTITY && tree instanceof JavaSourceFile) {
                    return new JavaIsoVisitor<ExecutionContext>() {
                        @Override
                        public J.Annotation visitAnnotation(J.Annotation annotation, ExecutionContext ctx) {
                            J.Annotation a = super.visitAnnotation(annotation, ctx);
                            if (!isImplicit(a, getCursor(), true)) {
                                return a;
                            }
                            J.Assignment strategy = strategy(a);
                            if (strategy != null) {
                                // `strategy = GenerationType.AUTO`, however qualified
                                J.FieldAccess auto = (J.FieldAccess) strategy.getAssignment();
                                JavaType.Variable fieldType = auto.getName().getFieldType();
                                J.FieldAccess identity = auto.withName(auto.getName()
                                        .withSimpleName("IDENTITY")
                                        .withFieldType(fieldType == null ? null : fieldType.withName("IDENTITY")));
                                return a.withArguments(ListUtils.map(a.getArguments(), arg ->
                                        arg == strategy ? strategy.withAssignment(identity) : arg));
                            }
                            String pkg = TypeUtils.isOfClassType(a.getType(), "javax.persistence.GeneratedValue") ?
                                    "javax.persistence" : "jakarta.persistence";
                            maybeAddImport(pkg + ".GenerationType");
                            return JavaTemplate.builder("strategy = GenerationType.IDENTITY")
                                    .imports(pkg + ".GenerationType")
                                    .javaParser(JavaParser.fromJavaVersion().dependsOn(
                                            "package " + pkg + "; public enum GenerationType { TABLE, SEQUENCE, IDENTITY, AUTO }",
                                            "package " + pkg + "; public @interface GeneratedValue { " +
                                            "GenerationType strategy() default GenerationType.AUTO; String generator() default \"\"; }"))
                                    .build()
                                    .apply(getCursor(), a.getCoordinates().replaceArguments());
                        }
                    }.visit(tree, ctx);
                }
                return tree;
            }
        };
    }

    private static Decision decide(Accumulator acc) {
        if (acc.decision != null) {
            return acc.decision;
        }
        boolean disabled = false;
        boolean namingStrategySet = false;
        Set<String> databases = new HashSet<>();
        for (Map.Entry<Path, Map<String, String>> config : acc.configValues.entrySet()) {
            if (!isMainConfig(acc, config.getKey(), acc.inSourceSet.contains(config.getKey()))) {
                continue;
            }
            Map<String, String> values = config.getValue();
            namingStrategySet |= values.containsKey(NAMING_STRATEGY);
            for (String key : NEW_GENERATOR_MAPPINGS) {
                disabled |= "false".equalsIgnoreCase(values.get(key));
            }
            for (String key : DATABASE_KEYS) {
                String database = database(values.get(key));
                if (database != null) {
                    databases.add(database);
                }
            }
        }
        // Hibernate 5 ignored `db_structure_naming_strategy`, so where the new generator mappings were off, the
        // database alone says what it did.
        Decision decision;
        if (!disabled) {
            decision = namingStrategySet ? Decision.NONE : Decision.LEGACY_NAMING;
        } else if (databases.size() != 1) {
            decision = Decision.NONE;
        } else if ("identity".equals(databases.iterator().next())) {
            decision = Decision.IDENTITY;
        } else {
            decision = namingStrategySet ? Decision.NONE : Decision.LEGACY_NAMING;
        }
        acc.decision = decision;
        return decision;
    }

    private static @Nullable String database(@Nullable String value) {
        if (value == null) {
            return null;
        }
        String lower = value.toLowerCase(Locale.ROOT);
        if (lower.startsWith("jdbc:")) {
            // Only the subprotocol, as in `jdbc:mysql://postgres-host/app`, after a wrapper such as `jdbc:p6spy:mysql:`
            String[] parts = lower.split(":");
            lower = parts.length > 2 && JDBC_WRAPPERS.contains(parts[1]) ? parts[2] : parts[1];
        }
        for (String database : SEQUENCE_DATABASES) {
            if (lower.contains(database)) {
                return "sequence";
            }
        }
        for (String database : IDENTITY_DATABASES) {
            if (lower.contains(database)) {
                return "identity";
            }
        }
        return null;
    }

    private static boolean isMainConfig(Accumulator acc, Path sourcePath, boolean inSourceSet) {
        return (inSourceSet || acc.configFiles.isSpringConfigFile(sourcePath)) &&
               !sourcePath.toString().replace('\\', '/').contains("src/test/");
    }

    private static @Nullable String value(SourceFile sourceFile, String key) {
        if (sourceFile instanceof Properties.File) {
            for (Properties.Entry entry : FindProperties.find((Properties.File) sourceFile, key, true)) {
                return entry.getValue().getText().trim();
            }
        } else if (sourceFile instanceof Yaml.Documents) {
            for (Yaml.Block block : FindProperty.find((Yaml.Documents) sourceFile, key, true)) {
                if (block instanceof Yaml.Scalar) {
                    return ((Yaml.Scalar) block).getValue().trim();
                }
            }
        }
        return null;
    }

    /**
     * Whether a {@code @GeneratedValue} leaves the generator to Hibernate: it names no generator and its strategy is
     * {@code AUTO} or, unless only {@code AUTO} counts, {@code SEQUENCE} or {@code TABLE}. A {@code UUID} id is left
     * out, since Hibernate 5 and 6 both generate it with a {@code UUIDGenerator}.
     */
    private static boolean isImplicit(J.Annotation annotation, Cursor cursor, boolean autoOnly) {
        if (!GENERATED_VALUE_JAVAX.matches(annotation) && !GENERATED_VALUE_JAKARTA.matches(annotation)) {
            return false;
        }
        String strategy = "AUTO";
        for (Expression argument : annotation.getArguments() == null ?
                Collections.<Expression>emptyList() : annotation.getArguments()) {
            if (!(argument instanceof J.Assignment)) {
                continue;
            }
            J.Assignment assignment = (J.Assignment) argument;
            String name = ((J.Identifier) assignment.getVariable()).getSimpleName();
            if ("generator".equals(name)) {
                Expression value = assignment.getAssignment();
                if (!(value instanceof J.Literal) || !"".equals(((J.Literal) value).getValue())) {
                    return false;
                }
            } else if ("strategy".equals(name)) {
                J.Identifier constant = assignment.getAssignment() instanceof J.FieldAccess ?
                        ((J.FieldAccess) assignment.getAssignment()).getName() :
                        assignment.getAssignment() instanceof J.Identifier && !autoOnly ? (J.Identifier) assignment.getAssignment() : null;
                JavaType.Variable fieldType = constant == null ? null : constant.getFieldType();
                if (fieldType == null ||
                    !TypeUtils.isOfClassType(fieldType.getOwner(), "javax.persistence.GenerationType") &&
                    !TypeUtils.isOfClassType(fieldType.getOwner(), "jakarta.persistence.GenerationType")) {
                    return false;
                }
                strategy = fieldType.getName();
            }
        }
        if (!"AUTO".equals(strategy) && (autoOnly || !"SEQUENCE".equals(strategy) && !"TABLE".equals(strategy))) {
            return false;
        }
        Object parent = cursor.getParentTreeCursor().getValue();
        JavaType idType = parent instanceof J.VariableDeclarations ? ((J.VariableDeclarations) parent).getType() :
                parent instanceof J.MethodDeclaration ? ((J.MethodDeclaration) parent).getType() : null;
        return !TypeUtils.isOfClassType(idType, "java.util.UUID");
    }

    private static J.@Nullable Assignment strategy(J.Annotation annotation) {
        if (annotation.getArguments() == null) {
            return null;
        }
        for (Expression argument : annotation.getArguments()) {
            if (argument instanceof J.Assignment &&
                "strategy".equals(((J.Identifier) ((J.Assignment) argument).getVariable()).getSimpleName())) {
                return (J.Assignment) argument;
            }
        }
        return null;
    }
}
