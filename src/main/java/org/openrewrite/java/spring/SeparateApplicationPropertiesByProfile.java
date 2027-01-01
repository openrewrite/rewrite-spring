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
package org.openrewrite.java.spring;

import lombok.EqualsAndHashCode;
import lombok.Value;
import org.jspecify.annotations.Nullable;
import org.openrewrite.*;
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.marker.JavaProject;
import org.openrewrite.marker.Markers;
import org.openrewrite.properties.PropertiesParser;
import org.openrewrite.properties.PropertiesVisitor;
import org.openrewrite.properties.tree.Properties;

import java.nio.file.Path;
import java.util.*;

import static java.util.Collections.emptyList;
import static java.util.Collections.singletonList;
import static java.util.stream.Collectors.toList;
import static java.util.stream.Collectors.toSet;
import static org.openrewrite.properties.tree.Properties.Comment.Delimiter.EXCLAMATION_MARK;
import static org.openrewrite.properties.tree.Properties.Comment.Delimiter.HASH_TAG;

@Value
@EqualsAndHashCode(callSuper = false)
public class SeparateApplicationPropertiesByProfile extends ScanningRecipe<SeparateApplicationPropertiesByProfile.Accumulator> {

    String displayName = "Separate `application.properties` by profile";

    String description = "Separating `application.properties` into separate files based on profiles.";

    @Override
    public Accumulator getInitialValue(ExecutionContext ctx) {
        return new Accumulator();
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getScanner(Accumulator acc) {
        return new TreeVisitor<Tree, ExecutionContext>() {
            @Override
            public @Nullable Tree visit(@Nullable Tree tree, ExecutionContext ctx) {
                if (!(tree instanceof Properties.File)) {
                    return tree;
                }

                Properties.File propertyFile = (Properties.File) tree;
                Optional<JavaProject> javaProject = propertyFile.getMarkers().findFirst(JavaProject.class);
                if (!javaProject.isPresent()) {
                    return tree;
                }

                // Get or create the module info using the JavaProject marker as the key
                ModulePropertyInfo moduleInfo = acc.moduleProperties.computeIfAbsent(javaProject.get(), k -> new ModulePropertyInfo());
                if (propertyFile.getSourcePath().endsWith("application.properties")) {
                    moduleInfo.extractedProfileProperties = extractPropertiesPerProfile(propertyFile);
                } else if (propertyFile.getSourcePath().getFileName().toString().matches("application-[^/]+\\.properties")) {
                    moduleInfo.existingProfileProperties.add(propertyFile.getSourcePath());
                }
                return tree;
            }
        };
    }


    @Override
    public Collection<? extends SourceFile> generate(Accumulator acc, ExecutionContext ctx) {
        Set<SourceFile> newSourceFiles = new HashSet<>();
        PropertiesParser propertiesParser = PropertiesParser.builder().build();
        for (Map.Entry<JavaProject, ModulePropertyInfo> entry : acc.moduleProperties.entrySet()) {
            JavaProject javaProject = entry.getKey();
            ModulePropertyInfo moduleInfo = entry.getValue();
            for (Path fileToCreate : moduleInfo.extractedProfileProperties.keySet()) {
                if (!moduleInfo.existingProfileProperties.contains(fileToCreate)) {
                    newSourceFiles.addAll(propertiesParser.parse("")
                            .map(brandNewFile -> (SourceFile) brandNewFile.withSourcePath(fileToCreate)
                                    .withMarkers(Markers.build(singletonList(javaProject))))
                            .collect(toList()));
                }
            }
        }
        return newSourceFiles;
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor(Accumulator acc) {
        return new PropertiesVisitor<ExecutionContext>() {
            @Override
            public Properties visitFile(Properties.File file, ExecutionContext ctx) {
                Optional<JavaProject> javaProject = file.getMarkers().findFirst(JavaProject.class);
                if (!javaProject.isPresent()) {
                    return file;
                }

                ModulePropertyInfo moduleInfo = acc.moduleProperties.get(javaProject.get());
                if (moduleInfo == null) {
                    return file;
                }

                if (file.getSourcePath().endsWith("application.properties")) {
                    if (moduleInfo.extractedProfileProperties.isEmpty()) {
                        return file;
                    }
                    // Remove only profile-specific sections, keep other sections (e.g. on-cloud-platform)
                    List<Properties.Content> contentList = file.getContent();
                    List<Properties.Content> kept = new ArrayList<>();
                    int i = 0;
                    while (i < contentList.size()) {
                        if (isSeparator(contentList.get(i))) {
                            int sectionStart = i;
                            i++;
                            boolean isProfileSection = false;
                            while (i < contentList.size() && !isSeparator(contentList.get(i))) {
                                if (isSingleProfile(contentList.get(i))) {
                                    isProfileSection = true;
                                }
                                i++;
                            }
                            if (!isProfileSection) {
                                for (int j = sectionStart; j < i; j++) {
                                    kept.add(contentList.get(j));
                                }
                            }
                        } else {
                            kept.add(contentList.get(i));
                            i++;
                        }
                    }
                    return file.withContent(kept);
                }

                // Append extracted content to (now) existing profile-specific files
                String extracted = moduleInfo.extractedProfileProperties.get(file.getSourcePath());
                if (extracted == null) {
                    return file;
                }
                // A value in the profile-specific file takes precedence over one in the section
                Set<String> existingKeys = file.getContent().stream()
                        .filter(Properties.Entry.class::isInstance)
                        .map(content -> ((Properties.Entry) content).getKey())
                        .collect(toSet());
                return file.withContent(ListUtils.concatAll(file.getContent(), ListUtils.filter(parse(extracted).getContent(),
                        content -> !(content instanceof Properties.Entry) || !existingKeys.contains(((Properties.Entry) content).getKey()))));
            }
        };
    }

    private Map<Path, String> extractPropertiesPerProfile(Properties.File propertyFile) {
        Path applicationProperties = propertyFile.getSourcePath();
        List<Properties.Content> contentList = propertyFile.getContent();

        Map<Path, String> map = new HashMap<>();
        int index = 0;
        while (index < contentList.size()) {
            if (isSeparator(contentList.get(index))) {
                List<Properties.Content> newContent = extractProfileContent(contentList, ++index);
                if (!newContent.isEmpty() && newContent.get(0) instanceof Properties.Entry) {
                    String profileName = ((Properties.Entry) newContent.get(0)).getValue().getText();
                    map.merge(applicationProperties.resolveSibling(String.format("application-%s.properties", profileName)),
                            propertyFile.withContent(newContent.subList(1, newContent.size())).withEof("")
                                    .printAll(new PrintOutputCapture<>(0, PrintOutputCapture.MarkerPrinter.SANITIZED)),
                            String::concat);
                }
            } else {
                index++;
            }
        }
        return map;
    }

    private static Properties.File parse(String properties) {
        return PropertiesParser.builder().build().parse(properties)
                .findFirst()
                .filter(Properties.File.class::isInstance)
                .map(Properties.File.class::cast)
                .orElseThrow(() -> new IllegalArgumentException("Could not parse as properties"));
    }

    private List<Properties.Content> extractProfileContent(List<Properties.Content> contentList, int index) {
        List<Properties.Content> list = new ArrayList<>();
        boolean hasOnProfile = false;
        while (index < contentList.size() && !isSeparator(contentList.get(index))) {
            if (isSingleProfile(contentList.get(index))) {
                list.add(0, contentList.get(index));
                hasOnProfile = true;
            } else {
                list.add(contentList.get(index));
            }
            index++;
        }
        return hasOnProfile ? list : emptyList();
    }

    // Lists and expressions such as `dev | test` don't name a file that Spring loads
    private static boolean isSingleProfile(Properties.Content c) {
        return c instanceof Properties.Entry &&
                "spring.config.activate.on-profile".equals(((Properties.Entry) c).getKey()) &&
                ((Properties.Entry) c).getValue().getText().matches("[\\w.@+-]+");
    }

    private boolean isSeparator(Properties.Content c) {
        return c instanceof Properties.Comment &&
                "---".equals(((Properties.Comment) c).getMessage()) &&
                ((((Properties.Comment) c).getDelimiter() == HASH_TAG) ||
                        ((Properties.Comment) c).getDelimiter() == EXCLAMATION_MARK);
    }

    public static class Accumulator {
        // Map from a module's JavaProject marker to its property file info
        Map<JavaProject, ModulePropertyInfo> moduleProperties = new HashMap<>();
    }

    public static class ModulePropertyInfo {
        Set<Path> existingProfileProperties = new HashSet<>();
        // The printed properties of each profile, by the path of its file
        Map<Path, String> extractedProfileProperties = new HashMap<>();
    }
}
