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
package org.openrewrite.java.spring;

import lombok.EqualsAndHashCode;
import lombok.Value;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.openrewrite.*;
import org.openrewrite.properties.AddPropertyComment;
import org.openrewrite.properties.tree.Properties;
import org.openrewrite.yaml.CommentOutProperty;
import org.openrewrite.yaml.tree.Yaml;

@EqualsAndHashCode(callSuper = false)
@Value
public class CommentOutSpringPropertyKey extends ScanningRecipe<SpringConfigFiles> {

    String displayName = "Comment out Spring properties";

    String description = "Add comment to specified Spring properties, and optionally comment out the property.";

    @Option(displayName = "Property key",
            description = "The name of the property key to comment out.",
            example = "management.metrics.binders.files.enabled")
    String propertyKey;

    @Option(displayName = "Comment",
            description = "Comment to replace the property key.",
            example = "This property is deprecated and no longer applicable starting from Spring Boot 3.0.x")
    String comment;

    @Option(displayName = "Comment out property",
            description = "If `false` the property is kept and only the comment is added. Defaults to `true`.",
            required = false)
    @Nullable
    Boolean commentOutProperty;

    @Override
    public String getInstanceNameSuffix() {
        return String.format("`%s`", propertyKey);
    }

    @Override
    public SpringConfigFiles getInitialValue(ExecutionContext ctx) {
        return new SpringConfigFiles();
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getScanner(SpringConfigFiles acc) {
        return acc.getScanner();
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor(SpringConfigFiles acc) {
        boolean commentOut = !Boolean.FALSE.equals(commentOutProperty);
        Recipe changeProperties = new AddPropertyComment(propertyKey, comment, commentOut);
        Recipe changeYaml = new CommentOutProperty(propertyKey, comment, commentOut);
        return Preconditions.check(new IsPossibleSpringConfigFile(acc), new TreeVisitor<Tree, ExecutionContext>() {
            @Override
            public @Nullable Tree preVisit(@NonNull Tree tree, ExecutionContext ctx) {
                stopAfterPreVisit();
                if (tree instanceof Properties.File) {
                    return changeProperties.getVisitor().visit(tree, ctx);
                }
                if (tree instanceof Yaml.Documents) {
                    return changeYaml.getVisitor().visit(tree, ctx);
                }
                return tree;
            }
        });
    }
}
