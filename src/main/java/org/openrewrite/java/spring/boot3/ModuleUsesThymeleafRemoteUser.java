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
import org.openrewrite.java.marker.JavaProject;
import org.openrewrite.marker.SearchResult;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

public class ModuleUsesThymeleafRemoteUser extends ScanningRecipe<Set<JavaProject>> {

    static final Pattern REMOTE_USER = Pattern.compile("#(?:httpServletRequest|request)\\??\\.(?:remoteUser\\b|getRemoteUser\\(\\))");

    @Getter
    final String displayName = "Find modules whose Thymeleaf templates read the request's remote user";

    @Getter
    final String description = "Marks every source file of a module that has an HTML template reading `#httpServletRequest.remoteUser` " +
            "or `#request.remoteUser`. Intended as a precondition for recipes that replace them.";

    @Override
    public Set<JavaProject> getInitialValue(ExecutionContext ctx) {
        return new HashSet<>();
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getScanner(Set<JavaProject> modules) {
        return new TreeVisitor<Tree, ExecutionContext>() {
            @Override
            public @Nullable Tree visit(@Nullable Tree tree, ExecutionContext ctx) {
                if (tree instanceof SourceFile) {
                    SourceFile sourceFile = (SourceFile) tree;
                    Optional<JavaProject> module = sourceFile.getMarkers().findFirst(JavaProject.class);
                    if (module.isPresent() && !modules.contains(module.get()) &&
                        sourceFile.getSourcePath().toString().endsWith(".html") &&
                        REMOTE_USER.matcher(sourceFile.printAll()).find()) {
                        modules.add(module.get());
                    }
                }
                return tree;
            }
        };
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor(Set<JavaProject> modules) {
        return new TreeVisitor<Tree, ExecutionContext>() {
            @Override
            public @Nullable Tree visit(@Nullable Tree tree, ExecutionContext ctx) {
                if (tree instanceof SourceFile && ((SourceFile) tree).getMarkers().findFirst(JavaProject.class)
                        .filter(modules::contains).isPresent()) {
                    return SearchResult.found(tree);
                }
                return tree;
            }
        };
    }
}
