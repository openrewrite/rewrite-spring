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
package org.openrewrite.java.spring.boot2;

import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.mavenProject;
import static org.openrewrite.java.Assertions.srcMainResources;
import static org.openrewrite.properties.Assertions.properties;
import static org.openrewrite.yaml.Assertions.yaml;

class SpringBoot20ActuatorPathTest implements RewriteTest {
    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipeFromResources("org.openrewrite.java.spring.boot2.SpringBootProperties_2_0");
    }

    @DocumentExample
    @Test
    void preservesEndpointPrefixOnApplicationPort() {
        rewriteRun(
                mavenProject("app",
                        srcMainResources(
                                properties(
                                        "management.context-path=/management",
                                        "management.endpoints.web.base-path=/management"
                                ),
                                yaml(
                                        """
                                                management:
                                                  context-path: /management
                                                """,
                                        """
                                                management:
                                                  endpoints:
                                                    web:
                                                      base-path: /management
                                                """
                                )
                        )
                )
        );
    }

    @Test
    void preservesEndpointPrefixOnSeparatePort() {
        rewriteRun(
                mavenProject("app",
                        srcMainResources(
                                properties(
                                        """
                                                management.port=9090
                                                management.context-path=/management
                                                """,
                                        """
                                                management.server.port=9090
                                                management.endpoints.web.base-path=/management
                                                """
                                )
                        )
                )
        );
    }
}
