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
import org.jspecify.annotations.Nullable;
import org.openrewrite.*;
import org.openrewrite.properties.DeleteProperty;
import org.openrewrite.properties.tree.Properties;
import org.openrewrite.yaml.tree.Yaml;

import java.util.ArrayList;
import java.util.List;

import static java.util.Arrays.asList;
import static java.util.Collections.singletonList;

@EqualsAndHashCode(callSuper = false)
@Value
public class DeleteSpringProperty extends ScanningRecipe<SpringConfigFiles> {

    @Option(displayName = "Property key",
            description = "The property key to delete. Supports glob expressions",
            example = "management.endpoint.configprops.*")
    String propertyKey;

    @Override
    public String getInstanceNameSuffix() {
        return String.format("`%s`", propertyKey);
    }

    String displayName = "Delete a Spring configuration property";

    String description = "Delete a spring configuration property from any configuration file that contains a matching key. " +
            "Nested keys under a property key without a glob are deleted too.";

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
        List<String> keyPatterns = containsGlob(propertyKey) ?
                singletonList(propertyKey) :
                asList(
                    propertyKey,
                    propertyKey + ".*",
                    propertyKey + "[*");
        List<org.openrewrite.yaml.DeleteProperty> yamlDeletes = new ArrayList<>(keyPatterns.size());
        List<DeleteProperty> propertiesDeletes = new ArrayList<>(keyPatterns.size());
        for (String keyPattern : keyPatterns) {
            yamlDeletes.add(new org.openrewrite.yaml.DeleteProperty(keyPattern, false, true, null));
            propertiesDeletes.add(new DeleteProperty(keyPattern, true));
        }

        return Preconditions.check(new IsPossibleSpringConfigFile(acc), new TreeVisitor<Tree, ExecutionContext>() {
            @Override
            public @Nullable Tree visit(@Nullable Tree t, ExecutionContext ctx) {
                if (t instanceof Yaml.Documents) {
                    for (org.openrewrite.yaml.DeleteProperty delete : yamlDeletes) {
                        t = delete.getVisitor().visitNonNull(t, ctx);
                    }
                } else if (t instanceof Properties.File) {
                    for (DeleteProperty delete : propertiesDeletes) {
                        t = delete.getVisitor().visitNonNull(t, ctx);
                    }
                }
                return t;
            }
        });
    }

    private static boolean containsGlob(String propertyKey) {
        return propertyKey.indexOf('*') >= 0 || propertyKey.indexOf('?') >= 0;
    }
}
