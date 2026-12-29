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
import org.openrewrite.ExecutionContext;
import org.openrewrite.Parser;
import org.openrewrite.ScanningRecipe;
import org.openrewrite.SourceFile;
import org.openrewrite.Tree;
import org.openrewrite.TreeVisitor;
import org.openrewrite.internal.StringUtils;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.marker.JavaProject;
import org.openrewrite.java.marker.JavaSourceSet;
import org.openrewrite.java.marker.JavaVersion;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaSourceFile;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.TypeUtils;
import org.openrewrite.xml.XmlVisitor;
import org.openrewrite.xml.tree.Xml;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static java.util.Collections.singletonList;
import static java.util.Objects.requireNonNull;

public class CopyRemovedMultiActionController extends ScanningRecipe<Map<JavaProject, CopyRemovedMultiActionController.Usage>> {
    private static final String MULTIACTION = "org.springframework.web.servlet.mvc.multiaction";

    /**
     * The removed classes, and the other removed classes that each of them uses.
     */
    private static final Map<String, List<String>> REMOVED_CLASSES = new LinkedHashMap<>();

    static {
        REMOVED_CLASSES.put("AbstractUrlMethodNameResolver", singletonList("MethodNameResolver"));
        REMOVED_CLASSES.put("InternalPathMethodNameResolver", singletonList("AbstractUrlMethodNameResolver"));
        REMOVED_CLASSES.put("MethodNameResolver", singletonList("NoSuchRequestHandlingMethodException"));
        REMOVED_CLASSES.put("MultiActionController", asList("InternalPathMethodNameResolver", "MethodNameResolver", "NoSuchRequestHandlingMethodException"));
        REMOVED_CLASSES.put("NoSuchRequestHandlingMethodException", emptyList());
        REMOVED_CLASSES.put("ParameterMethodNameResolver", asList("MethodNameResolver", "NoSuchRequestHandlingMethodException"));
        REMOVED_CLASSES.put("PropertiesMethodNameResolver", singletonList("AbstractUrlMethodNameResolver"));
    }

    @Getter
    final String displayName = "Copy the removed `MultiActionController` classes into projects that use them";

    @Getter
    final String description = "Spring Framework 5.0 removed the `org.springframework.web.servlet.mvc.multiaction` package, which has no " +
            "drop-in replacement. This copies the classes of that package that a project uses, in Java or in Spring XML, " +
            "from Spring Framework 4.3 into the main source set of the project, so that its controllers keep working until " +
            "they are rewritten to use `@RequestMapping`.";

    @Override
    public Map<JavaProject, Usage> getInitialValue(ExecutionContext ctx) {
        return new LinkedHashMap<>();
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getScanner(Map<JavaProject, Usage> acc) {
        return new TreeVisitor<Tree, ExecutionContext>() {
            @Override
            public @Nullable Tree visit(@Nullable Tree tree, ExecutionContext ctx) {
                if (tree instanceof SourceFile) {
                    ((SourceFile) tree).getMarkers().findFirst(JavaProject.class).ifPresent(project -> {
                        if (tree instanceof JavaSourceFile) {
                            scanJava((JavaSourceFile) tree, acc.computeIfAbsent(project, p -> new Usage()));
                        } else if (tree instanceof Xml.Document) {
                            scanBeans((Xml.Document) tree, acc.computeIfAbsent(project, p -> new Usage()));
                        }
                    });
                }
                return tree;
            }

            private void scanJava(JavaSourceFile cu, Usage usage) {
                for (J.ClassDeclaration declared : cu.getClasses()) {
                    usage.addDeclared(declared.getType());
                }
                boolean usesRemovedClass = false;
                for (JavaType type : cu.getTypesInUse().getTypesInUse()) {
                    usesRemovedClass |= usage.addUsed(TypeUtils.asFullyQualified(type));
                }
                // Prefer a source directory that uses a removed class, as a project can have several
                if (cu instanceof J.CompilationUnit && (usage.sourceRoot == null || usesRemovedClass && !usage.sourceRootUsesRemovedClass) &&
                    cu.getMarkers().findFirst(JavaSourceSet.class).filter(s -> "main".equals(s.getName())).isPresent()) {
                    usage.sourceRoot = sourceRoot(cu);
                    usage.sourceRootUsesRemovedClass = usesRemovedClass;
                    usage.javaVersion = cu.getMarkers().findFirst(JavaVersion.class).orElse(null);
                }
            }

            private Path sourceRoot(JavaSourceFile cu) {
                Path root = cu.getSourcePath().getParent();
                int depth = cu.getPackageDeclaration() == null ? 0 : cu.getPackageDeclaration().getPackageName().split("\\.").length;
                for (int i = 0; i < depth && root != null; i++) {
                    root = root.getParent();
                }
                return root == null ? Paths.get("") : root;
            }

            private void scanBeans(Xml.Document document, Usage usage) {
                new XmlVisitor<Usage>() {
                    @Override
                    public Xml visitTag(Xml.Tag tag, Usage u) {
                        if ("bean".equals(tag.getName())) {
                            for (Xml.Attribute attribute : tag.getAttributes()) {
                                if ("class".equals(attribute.getKeyAsString())) {
                                    u.addUsed(JavaType.ShallowClass.build(attribute.getValueAsString()));
                                }
                            }
                        }
                        return super.visitTag(tag, u);
                    }
                }.visit(document, usage);
            }
        };
    }

    @Override
    public Collection<SourceFile> generate(Map<JavaProject, Usage> acc, ExecutionContext ctx) {
        List<SourceFile> copies = new ArrayList<>();
        acc.forEach((project, usage) -> {
            Set<String> missing = usage.missing();
            if (usage.sourceRoot == null || missing.isEmpty()) {
                return;
            }
            Path directory = usage.sourceRoot.resolve(MULTIACTION.replace('.', '/'));
            List<Parser.Input> inputs = new ArrayList<>();
            for (String className : missing) {
                inputs.add(Parser.Input.fromString(directory.resolve(className + ".java"), source(className)));
            }
            JavaParser.fromJavaVersion()
                    .classpathFromResources(ctx, "javax.servlet-api-4", "spring-beans-5", "spring-context-5", "spring-core-5",
                            "spring-jcl-5", "spring-web-5", "spring-webmvc-5")
                    .build()
                    .parseInputs(inputs, null, ctx)
                    .map(copy -> (SourceFile) copy.withMarkers(copy.getMarkers()
                            .addIfAbsent(project)
                            .addIfAbsent(usage.javaVersion)))
                    .forEach(copies::add);
        });
        return copies;
    }

    private static String source(String className) {
        InputStream source = CopyRemovedMultiActionController.class.getResourceAsStream("multiaction/" + className + ".java.template");
        return StringUtils.readFully(requireNonNull(source), StandardCharsets.UTF_8);
    }

    static class Usage {
        private final Set<String> used = new TreeSet<>();
        private final Set<String> declared = new HashSet<>();

        @Nullable
        private Path sourceRoot;

        private boolean sourceRootUsesRemovedClass;

        @Nullable
        private JavaVersion javaVersion;

        private void addDeclared(JavaType.@Nullable FullyQualified type) {
            if (type != null && MULTIACTION.equals(type.getPackageName())) {
                declared.add(type.getClassName());
            }
        }

        private boolean addUsed(JavaType.@Nullable FullyQualified type) {
            if (type != null && MULTIACTION.equals(type.getPackageName()) && REMOVED_CLASSES.containsKey(type.getClassName())) {
                used.add(type.getClassName());
                return true;
            }
            return false;
        }

        private Set<String> missing() {
            Set<String> missing = new TreeSet<>();
            Deque<String> queue = new ArrayDeque<>(used);
            while (!queue.isEmpty()) {
                String className = queue.remove();
                if (!declared.contains(className) && missing.add(className)) {
                    queue.addAll(REMOVED_CLASSES.get(className));
                }
            }
            return missing;
        }
    }
}
