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

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.srcMainResources;
import static org.openrewrite.java.Assertions.srcTestResources;
import static org.openrewrite.yaml.Assertions.yaml;

class SeparateApplicationYamlByProfileTest implements RewriteTest {
    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new SeparateApplicationYamlByProfile());
    }

    @DocumentExample
    @Test
    void separateProfile() {
        rewriteRun(
                //language=yaml
                srcMainResources(
                        yaml(
                                """
                                        name: main
                                        ---
                                        spring:
                                          config:
                                            activate:
                                              on-profile: test
                                        name: test
                                        """,
                                """
                                        name: main
                                        """,
                                spec -> spec.path("application.yml").noTrim()
                        ),
                        yaml(
                                doesNotExist(),
                                "name: test",
                                spec -> spec.path("application-test.yml")
                        )
                )
        );
    }

    @Test
    void separateProfileList() {
        rewriteRun(
                //language=yaml
                srcMainResources(
                        yaml(
                                """
                                        name: main
                                        ---
                                        spring:
                                          config:
                                            activate:
                                              on-profile:
                                                - test
                                                - unit-test
                                        name: test
                                        """,
                                """
                                        name: main
                                        """,
                                spec -> spec.path("application.yml").noTrim()
                        ),
                        yaml(
                                doesNotExist(),
                                "name: test",
                                spec -> spec.path("application-test.yml")
                        ),
                        yaml(
                                doesNotExist(),
                                "name: test",
                                spec -> spec.path("application-unit-test.yml")
                        )
                )
        );
    }

    @Test
    void mergeIntoExistingProfileFilePreservesFormat() {
        rewriteRun(
                srcMainResources(
                        yaml(
                                """
                                        server:
                                          port: 8080
                                        ---
                                        spring:
                                          config:
                                            activate:
                                              on-profile: dev
                                          datasource:
                                            url: jdbc:mysql://devserver
                                            driver-class-name: com.mysql.jdbc.Driver
                                          jpa:
                                            hibernate:
                                              ddl-auto: update
                                            show-sql: true
                                        logging:
                                          level:
                                            root: DEBUG
                                        """,
                                """
                                        server:
                                          port: 8080
                                        """,
                                spec -> spec.path("application.yml").noTrim()
                        ),
                        yaml(
                                """
                                        server:
                                          port: 9090
                                        spring:
                                          datasource:
                                            password: devpassword
                                        """,
                                """
                                        server:
                                          port: 9090
                                        spring:
                                          datasource:
                                            password: devpassword
                                            url: jdbc:mysql://devserver
                                            driver-class-name: com.mysql.jdbc.Driver
                                          jpa:
                                            hibernate:
                                              ddl-auto: update
                                            show-sql: true
                                        logging:
                                          level:
                                            root: DEBUG
                                        """,
                                spec -> spec.path("application-dev.yml").noTrim()
                        )
                )
        );
    }

    @Test
    void mergeIntoExistingProfileFile() {
        rewriteRun(
                srcMainResources(
                        yaml(
                                """
                                        name: main
                                        ---
                                        spring:
                                          config:
                                            activate:
                                              on-profile: dev
                                        name: dev
                                        """,
                                """
                                        name: main
                                        """,
                                spec -> spec.path("application.yml").noTrim()
                        ),
                        yaml(
                                """
                                        existing: property
                                        """,
                                """
                                        existing: property
                                        name: dev
                                        """,
                                spec -> spec.path("application-dev.yml").noTrim()
                        )
                )
        );
    }

    @Test
    void doNotModifyExistingProfileFileWhenNoMatchingProfile() {
        rewriteRun(
                srcMainResources(
                        yaml(
                                """
                                        name: main
                                        ---
                                        spring:
                                          config:
                                            activate:
                                              on-profile: test
                                        name: test
                                        """,
                                """
                                        name: main
                                        """,
                                spec -> spec.path("application.yml").noTrim()
                        ),
                        yaml(
                                doesNotExist(),
                                "name: test",
                                spec -> spec.path("application-test.yml")
                        ),
                        yaml(
                                """
                                        existing: property
                                        """,
                                spec -> spec.path("application-dev.yml")
                        )
                )
        );
    }

    @Test
    void doNotModifyTestResourcesWhenMainResourcesAreSeparated() {
        rewriteRun(
                srcMainResources(
                        yaml(
                                """
                                        name: main
                                        ---
                                        spring:
                                          config:
                                            activate:
                                              on-profile: test
                                        name: test
                                        """,
                                """
                                        name: main
                                        """,
                                spec -> spec.path("application.yml").noTrim()
                        ),
                        yaml(
                                doesNotExist(),
                                "name: test",
                                spec -> spec.path("application-test.yml")
                        )
                ),
                srcTestResources(
                        yaml(
                                """
                                        spring:
                                          config:
                                            activate:
                                              on-profile: test
                                        name: test-value
                                        """,
                                spec -> spec.path("application.yml")
                        )
                )
        );
    }

    @Nested
    class NoChange {

        @Test
        void leaveProfileExpressionsAlone() {
            rewriteRun(
                    srcMainResources(
                            yaml(
                                    //language=yaml
                                    """
                                            spring:
                                              config:
                                                activate:
                                                  on-profile: !test
                                            name: test
                                            """,
                                    spec -> spec.path("application.yml")
                            )
                    )
            );
        }

        @Test
        void doNotModifyTestResourcesApplicationYaml() {
            rewriteRun(
                    srcTestResources(
                            yaml(
                                    """
                                            spring:
                                              config:
                                                activate:
                                                  on-profile: test
                                            name: test
                                            """,
                                    spec -> spec.path("application.yml")
                            )
                    )
            );
        }

        @Test
        void onCloudPlatformLeftAsIs() {
            rewriteRun(
                    srcMainResources(
                            yaml(
                                    //language=yaml
                                    """
                                            name: main
                                            ---
                                            spring:
                                              config:
                                                activate:
                                                  on-cloud-platform: kubernetes
                                            logging:
                                              structured:
                                                format:
                                                  console: logstash
                                            name: test
                                            """,
                                    spec -> spec.path("application.yml")
                            )
                    )
            );
        }
    }
}
