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
package org.openrewrite.java.spring.cloud2022;

import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.gradle.Assertions.buildGradle;
import static org.openrewrite.gradle.toolingapi.Assertions.withToolingApi;
import static org.openrewrite.java.Assertions.mavenProject;
import static org.openrewrite.maven.Assertions.pomXml;
import static org.openrewrite.properties.Assertions.properties;
import static org.openrewrite.yaml.Assertions.yaml;

class AddLoggingPatternLevelForSleuthTest implements RewriteTest {
    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new AddLoggingPatternLevelForSleuth());
    }

    @DocumentExample
    @Test
    void addLoggingPatternWhenUsingSleuth() {
        rewriteRun(
                mavenProject("project",
                        //language=xml
                        pomXml(
                                """
                                            <project>
                                            <modelVersion>4.0.0</modelVersion>
                                            <groupId>com.example</groupId>
                                            <artifactId>explicit-deps-app</artifactId>
                                            <version>0.0.1-SNAPSHOT</version>
                                            <dependencies>
                                                <dependency>
                                                    <groupId>org.springframework.cloud</groupId>
                                                    <artifactId>spring-cloud-starter-sleuth</artifactId>
                                                    <version>3.0.0</version>
                                                </dependency>
                                            </dependencies>
                                        </project>
                                        """),
                        //language=properties
                        properties(
                                "foo=bar",
                                """
                                        foo=bar
                                        # Logging pattern containing traceId and spanId; no longer provided through Sleuth by default
                                        logging.pattern.level=%5p [${spring.application.name:},%X{traceId:-},%X{spanId:-}]
                                        """,
                                s -> s.path("src/main/resources/application.properties")
                        ),
                        //language=yaml
                        yaml(
                                "",
                                """
                                        logging:
                                          pattern:
                                            # Logging pattern containing traceId and spanId; no longer provided through Sleuth by default
                                            level: '%5p [${spring.application.name:},%X{traceId:-},%X{spanId:-}]'
                                        """,
                                s -> s.path("src/main/resources/application.yml")
                        )
                )
        );
    }

    @Test
    void doNotAddWhenNotUsingSleuth() {
        rewriteRun(
                mavenProject("project",
                        //language=xml
                        pomXml(
                                """
                                            <project>
                                            <modelVersion>4.0.0</modelVersion>
                                            <groupId>com.example</groupId>
                                            <artifactId>explicit-deps-app</artifactId>
                                            <version>0.0.1-SNAPSHOT</version>
                                            <dependencies>
                                                <dependency>
                                                    <groupId>io.micrometer</groupId>
                                                    <artifactId>micrometer-tracing-bridge-brave</artifactId>
                                                    <version>1.1.1</version>
                                                </dependency>
                                            </dependencies>
                                        </project>
                                        """),
                        properties("", s -> s.path("src/main/resources/application.properties")),
                        yaml("", s -> s.path("src/main/resources/application.yml"))
                )
        );
    }

    @Test
    void onlyAddToModuleUsingSleuth() {
        rewriteRun(
                mavenProject("sleuth-app",
                        //language=xml
                        pomXml(
                                """
                                        <project>
                                            <modelVersion>4.0.0</modelVersion>
                                            <groupId>com.example</groupId>
                                            <artifactId>sleuth-app</artifactId>
                                            <version>0.0.1-SNAPSHOT</version>
                                            <dependencies>
                                                <dependency>
                                                    <groupId>org.springframework.cloud</groupId>
                                                    <artifactId>spring-cloud-starter-sleuth</artifactId>
                                                    <version>3.0.0</version>
                                                </dependency>
                                            </dependencies>
                                        </project>
                                        """
                        ),
                        //language=properties
                        properties(
                                "foo=bar",
                                """
                                        foo=bar
                                        # Logging pattern containing traceId and spanId; no longer provided through Sleuth by default
                                        logging.pattern.level=%5p [${spring.application.name:},%X{traceId:-},%X{spanId:-}]
                                        """,
                                s -> s.path("src/main/resources/application.properties")
                        )
                ),
                mavenProject("plain-app",
                        //language=xml
                        pomXml(
                                """
                                        <project>
                                            <modelVersion>4.0.0</modelVersion>
                                            <groupId>com.example</groupId>
                                            <artifactId>plain-app</artifactId>
                                            <version>0.0.1-SNAPSHOT</version>
                                        </project>
                                        """
                        ),
                        //language=properties
                        properties(
                                "foo=bar",
                                s -> s.path("src/main/resources/application.properties")
                        )
                )
        );
    }

    @Test
    void gradleProjectUsingSleuth() {
        rewriteRun(
                spec -> spec.beforeRecipe(withToolingApi()),
                mavenProject("project",
                        //language=groovy
                        buildGradle(
                                """
                                        plugins {
                                            id 'java'
                                        }
                                        repositories {
                                            mavenCentral()
                                        }
                                        dependencies {
                                            implementation 'org.springframework.cloud:spring-cloud-starter-sleuth:3.1.11'
                                        }
                                        """
                        ),
                        //language=properties
                        properties(
                                "foo=bar",
                                """
                                        foo=bar
                                        # Logging pattern containing traceId and spanId; no longer provided through Sleuth by default
                                        logging.pattern.level=%5p [${spring.application.name:},%X{traceId:-},%X{spanId:-}]
                                        """,
                                s -> s.path("src/main/resources/application.properties")
                        )
                )
        );
    }

    @Test
    void gradleProjectNotUsingSleuth() {
        rewriteRun(
                spec -> spec.beforeRecipe(withToolingApi()),
                mavenProject("project",
                        //language=groovy
                        buildGradle(
                                """
                                        plugins {
                                            id 'java'
                                        }
                                        repositories {
                                            mavenCentral()
                                        }
                                        dependencies {
                                            implementation 'io.micrometer:micrometer-tracing-bridge-brave:1.1.1'
                                        }
                                        """
                        ),
                        //language=properties
                        properties(
                                "foo=bar",
                                s -> s.path("src/main/resources/application.properties")
                        )
                )
        );
    }
}
