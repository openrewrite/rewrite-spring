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
import lombok.Value;
import org.jspecify.annotations.Nullable;
import org.openrewrite.ExecutionContext;
import org.openrewrite.PathUtils;
import org.openrewrite.ScanningRecipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.marker.JavaProject;
import org.openrewrite.xml.AddToTagVisitor;
import org.openrewrite.xml.RemoveContentVisitor;
import org.openrewrite.xml.XmlVisitor;
import org.openrewrite.xml.tree.Xml;

import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;

import static java.util.Collections.emptyMap;

public class MigrateCommonsMultipartResolver extends ScanningRecipe<MigrateCommonsMultipartResolver.Accumulator> {
    private static final String COMMONS_MULTIPART_RESOLVER = "org.springframework.web.multipart.commons.CommonsMultipartResolver";
    private static final String STANDARD_MULTIPART_RESOLVER = "org.springframework.web.multipart.support.StandardServletMultipartResolver";
    private static final String DISPATCHER_SERVLET = "org.springframework.web.servlet.DispatcherServlet";
    private static final String CHARACTER_ENCODING_FILTER = "org.springframework.web.filter.CharacterEncodingFilter";

    private static final Pattern NUMBER = Pattern.compile("-?\\d+");

    /**
     * The elements of `multipart-config` by the property they replace, in the order that the `web.xml` schema requires.
     */
    private static final Map<String, String> MULTIPART_CONFIG_BY_PROPERTY = new LinkedHashMap<>();

    static {
        MULTIPART_CONFIG_BY_PROPERTY.put("maxUploadSizePerFile", "max-file-size");
        MULTIPART_CONFIG_BY_PROPERTY.put("maxUploadSize", "max-request-size");
        MULTIPART_CONFIG_BY_PROPERTY.put("maxInMemorySize", "file-size-threshold");
    }

    @Getter
    final String displayName = "Replace `CommonsMultipartResolver` with `StandardServletMultipartResolver`";

    @Getter
    final String description = "Spring Framework 6.0 removed `CommonsMultipartResolver` in favor of the multipart support of the Servlet " +
            "container. This changes the bean in Spring XML, and moves its limits to a `multipart-config` of the " +
            "`DispatcherServlet` in `web.xml` that uses it. Resolvers are left as they are when no such servlet is found, or " +
            "when they have settings that `web.xml` can't express, such as property placeholders.";

    @Override
    public Accumulator getInitialValue(ExecutionContext ctx) {
        return new Accumulator();
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getScanner(Accumulator acc) {
        return new XmlVisitor<ExecutionContext>() {
            @Override
            public Xml visitDocument(Xml.Document document, ExecutionContext ctx) {
                Xml.Tag root = document.getRoot();
                // JSP and HTML fragments parse as XML documents without a root element
                if (root == null) {
                    return document;
                }
                JavaProject project = document.getMarkers().findFirst(JavaProject.class).orElse(null);
                if ("web-app".equals(localName(root))) {
                    scanServlets(root, document.getSourcePath(), project);
                } else if ("beans".equals(localName(root))) {
                    scanResolvers(root, document.getSourcePath(), project);
                }
                return document;
            }

            private void scanServlets(Xml.Tag webApp, Path path, @Nullable JavaProject project) {
                boolean setsEncoding = false;
                for (Xml.Tag filter : children(webApp, "filter")) {
                    setsEncoding |= CHARACTER_ENCODING_FILTER.equals(childValue(filter, "filter-class"));
                }
                for (Xml.Tag servlet : children(webApp, "servlet")) {
                    String name = childValue(servlet, "servlet-name");
                    if (name != null && isDispatcherServlet(servlet)) {
                        acc.servlets.add(new Servlet(path, project, name, contextConfigLocation(servlet), setsEncoding));
                    }
                }
            }

            private @Nullable String contextConfigLocation(Xml.Tag servlet) {
                for (Xml.Tag initParam : children(servlet, "init-param")) {
                    if ("contextConfigLocation".equals(childValue(initParam, "param-name"))) {
                        return childValue(initParam, "param-value");
                    }
                }
                return null;
            }

            private void scanResolvers(Xml.Tag beans, Path path, @Nullable JavaProject project) {
                new XmlVisitor<List<Resolver>>() {
                    @Override
                    public Xml visitTag(Xml.Tag tag, List<Resolver> resolvers) {
                        if (isCommonsMultipartResolver(tag)) {
                            resolvers.add(toResolver(tag, path, project));
                        }
                        return super.visitTag(tag, resolvers);
                    }
                }.visit(beans, acc.resolvers);
            }
        };
    }

    private static Resolver toResolver(Xml.Tag bean, Path path, @Nullable JavaProject project) {
        Map<String, String> properties = new HashMap<>();
        boolean supported = true;
        for (Xml.Attribute attribute : bean.getAttributes()) {
            if (attribute.getKeyAsString().startsWith("p:")) {
                properties.put(attribute.getKeyAsString().substring(2), attribute.getValueAsString());
            }
        }
        for (Xml.Tag child : bean.getChildren()) {
            String name = attributeValue(child, "name");
            if ("property".equals(localName(child)) && name != null) {
                String value = attributeValue(child, "value");
                properties.put(name, value == null ? childValue(child, "value") : value);
            } else if (!"description".equals(localName(child))) {
                supported = false;
            }
        }

        Map<String, String> multipartConfig = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : MULTIPART_CONFIG_BY_PROPERTY.entrySet()) {
            if (properties.containsKey(entry.getKey())) {
                String value = properties.remove(entry.getKey());
                supported &= value != null && NUMBER.matcher(value.trim()).matches();
                multipartConfig.put(entry.getValue(), value == null ? "" : value.trim());
            }
        }
        boolean hasEncoding = properties.remove("defaultEncoding") != null;
        properties.remove("resolveLazily");
        return new Resolver(path, project, multipartConfig, hasEncoding, supported && properties.isEmpty());
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor(Accumulator acc) {
        return new XmlVisitor<ExecutionContext>() {
            private Map<String, Map<String, String>> multipartConfigByServlet = emptyMap();

            @Override
            public Xml visitDocument(Xml.Document document, ExecutionContext ctx) {
                Migration migration = acc.getMigration();
                multipartConfigByServlet = migration.multipartConfigByServlet.getOrDefault(document.getSourcePath(), emptyMap());
                return multipartConfigByServlet.isEmpty() && !migration.resolverPaths.contains(document.getSourcePath()) ?
                        document :
                        super.visitDocument(document, ctx);
            }

            @Override
            public Xml visitTag(Xml.Tag tag, ExecutionContext ctx) {
                Xml.Tag t = (Xml.Tag) super.visitTag(tag, ctx);
                if (isCommonsMultipartResolver(t)) {
                    return useStandardResolver(t, ctx);
                }
                if ("servlet".equals(localName(t)) && isDispatcherServlet(t) && children(t, "multipart-config").isEmpty()) {
                    Map<String, String> multipartConfig = multipartConfigByServlet.get(childValue(t, "servlet-name"));
                    if (multipartConfig != null) {
                        return AddToTagVisitor.addToTag(t, multipartConfigTag(t, multipartConfig), getCursor().getParentOrThrow());
                    }
                }
                return t;
            }

            private Xml.Tag useStandardResolver(Xml.Tag bean, ExecutionContext ctx) {
                Xml.Tag b = bean.withAttributes(ListUtils.map(bean.getAttributes(), a -> {
                    if ("class".equals(a.getKeyAsString())) {
                        return a.withValue(a.getValue().withValue(STANDARD_MULTIPART_RESOLVER));
                    }
                    return a.getKeyAsString().startsWith("p:") && isReplaced(a.getKeyAsString().substring(2)) ? null : a;
                }));
                for (Xml.Tag property : children(bean, "property")) {
                    if (isReplaced(attributeValue(property, "name"))) {
                        b = (Xml.Tag) new RemoveContentVisitor<ExecutionContext>(property, false, true)
                                .visitNonNull(b, ctx, getCursor().getParentOrThrow());
                    }
                }
                return b.getContent() != null && b.getContent().isEmpty() ? b.withContent(null).withClosing(null) : b;
            }

            private boolean isReplaced(@Nullable String property) {
                return "defaultEncoding".equals(property) || MULTIPART_CONFIG_BY_PROPERTY.containsKey(property);
            }

            private Xml.Tag multipartConfigTag(Xml.Tag servlet, Map<String, String> multipartConfig) {
                String prefix = servlet.getName().substring(0, servlet.getName().length() - "servlet".length());
                if (multipartConfig.isEmpty()) {
                    return Xml.Tag.build("<" + prefix + "multipart-config/>");
                }
                StringBuilder tag = new StringBuilder("<" + prefix + "multipart-config>");
                multipartConfig.forEach((name, value) -> tag
                        .append("\n<").append(prefix).append(name).append('>')
                        .append(value)
                        .append("</").append(prefix).append(name).append('>'));
                return Xml.Tag.build(tag + "\n</" + prefix + "multipart-config>");
            }
        };
    }

    private static boolean isCommonsMultipartResolver(Xml.Tag tag) {
        return "bean".equals(localName(tag)) && COMMONS_MULTIPART_RESOLVER.equals(attributeValue(tag, "class"));
    }

    private static boolean isDispatcherServlet(Xml.Tag servlet) {
        return DISPATCHER_SERVLET.equals(childValue(servlet, "servlet-class"));
    }

    private static String localName(Xml.Tag tag) {
        return tag.getName().substring(tag.getName().indexOf(':') + 1);
    }

    private static List<Xml.Tag> children(Xml.Tag tag, String localName) {
        return ListUtils.filter(tag.getChildren(), child -> localName.equals(localName(child)));
    }

    private static @Nullable String childValue(Xml.Tag tag, String localName) {
        for (Xml.Tag child : children(tag, localName)) {
            return child.getValue().map(String::trim).orElse(null);
        }
        return null;
    }

    private static @Nullable String attributeValue(Xml.Tag tag, String name) {
        for (Xml.Attribute attribute : tag.getAttributes()) {
            if (name.equals(attribute.getKeyAsString())) {
                return attribute.getValueAsString();
            }
        }
        return null;
    }

    @Value
    static class Resolver {
        Path path;

        @Nullable
        JavaProject project;

        Map<String, String> multipartConfig;
        boolean hasEncoding;
        boolean supported;
    }

    @Value
    static class Servlet {
        Path path;

        @Nullable
        JavaProject project;

        String name;

        @Nullable
        String contextConfigLocation;

        boolean setsEncoding;

        boolean loads(Resolver resolver) {
            // Files outside the source sets, such as the `web.xml` of a deployment, belong to no project
            if (project != null && resolver.project != null && !project.equals(resolver.project)) {
                return false;
            }
            if (contextConfigLocation == null) {
                return resolver.path.endsWith(name + "-servlet.xml");
            }
            for (String location : contextConfigLocation.split("[,;\\s]+")) {
                String file = location.replaceFirst("^(classpath\\*?|file):", "").replaceFirst("^/+", "");
                if (!file.isEmpty() && PathUtils.matchesGlob(resolver.path, "**/" + file)) {
                    return true;
                }
            }
            return false;
        }

        boolean canUse(Resolver resolver) {
            return resolver.supported && (setsEncoding || !resolver.hasEncoding);
        }
    }

    @Value
    static class Migration {
        Set<Path> resolverPaths = new HashSet<>();
        Map<Path, Map<String, Map<String, String>>> multipartConfigByServlet = new HashMap<>();
    }

    static class Accumulator {
        final List<Resolver> resolvers = new ArrayList<>();
        final List<Servlet> servlets = new ArrayList<>();

        @Nullable
        private Migration migration;

        /**
         * A resolver and the servlets that use it only work when both change, so neither changes unless both can.
         */
        Migration getMigration() {
            if (migration == null) {
                Map<Servlet, List<Resolver>> resolversByServlet = new LinkedHashMap<>();
                Set<Path> unsupported = new HashSet<>();
                for (Servlet servlet : servlets) {
                    List<Resolver> used = resolversOf(servlet);
                    resolversByServlet.put(servlet, used);
                    for (Resolver resolver : used) {
                        if (!servlet.canUse(resolver) || !resolver.multipartConfig.equals(used.get(0).multipartConfig)) {
                            used.forEach(r -> unsupported.add(r.path));
                        }
                    }
                }

                migration = new Migration();
                resolversByServlet.forEach((servlet, used) -> {
                    if (!used.isEmpty() && used.stream().noneMatch(r -> unsupported.contains(r.path))) {
                        used.forEach(r -> migration.resolverPaths.add(r.path));
                        migration.multipartConfigByServlet
                                .computeIfAbsent(servlet.path, p -> new HashMap<>())
                                .put(servlet.name, used.get(0).multipartConfig);
                    }
                });
            }
            return migration;
        }

        private List<Resolver> resolversOf(Servlet servlet) {
            List<Resolver> own = ListUtils.filter(resolvers, servlet::loads);
            if (!own.isEmpty()) {
                List<Resolver> sameDirectory = ListUtils.filter(own, r -> Objects.equals(r.path.getParent(), servlet.path.getParent()));
                return sameDirectory.isEmpty() ? own : sameDirectory;
            }
            // Otherwise the resolver is in the root context, or in a file that another one imports
            return ListUtils.filter(resolvers, r -> !r.path.toString().endsWith("-servlet.xml") &&
                    (servlet.project == null || r.project == null || servlet.project.equals(r.project)) &&
                    servlets.stream().noneMatch(s -> s.loads(r)));
        }
    }
}
