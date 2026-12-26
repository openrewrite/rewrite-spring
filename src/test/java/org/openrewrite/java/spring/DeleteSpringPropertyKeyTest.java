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

import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.mavenProject;
import static org.openrewrite.java.Assertions.srcMainResources;
import static org.openrewrite.properties.Assertions.properties;
import static org.openrewrite.yaml.Assertions.yaml;


class DeleteSpringPropertyKeyTest implements RewriteTest {

    @DocumentExample
    @Test
    void deleteOnlyKey() {
        rewriteRun(
                spec -> spec.recipe(new DeleteSpringProperty("server.servlet-path")),
                mavenProject("project",
                        srcMainResources(
                                //language=properties
                                properties(
                                        """
                                                server.servlet-path=/tmp/my-server-path
                                                """,
                                        """
                                                """
                                ),
                                //language=yaml
                                yaml(
                                        """
                                                server:
                                                  servlet-path: /tmp/my-server-path
                                                """,
                                        """
                                                """
                                )
                        )
                )
        );
    }

    @Test
    void deleteFirstKey() {
        rewriteRun(
                spec -> spec.recipe(new DeleteSpringProperty("server.servlet.session.cookie.path")),
                mavenProject("project",
                        srcMainResources(
                                //language=properties
                                properties(
                                        """
                                                server.servlet.session.cookie.path=/cookie-monster
                                                server.servlet.session.cookie.name=fred
                                                """,
                                        """
                                                server.servlet.session.cookie.name=fred
                                                """
                                ),
                                //language=yaml
                                yaml(
                                        """
                                                server:
                                                  servlet:
                                                    session:
                                                      cookie:
                                                        path: /cookie-monster
                                                        name: fred
                                                """,
                                        """
                                                server:
                                                  servlet:
                                                    session:
                                                      cookie:
                                                        name: fred
                                                """
                                )
                        )
                )
        );
    }

    @Test
    void deleteLastKey() {
        rewriteRun(
                spec -> spec.recipe(new DeleteSpringProperty("server.servlet.session.cookie.path")),
                mavenProject("project",
                        srcMainResources(
                                //language=properties
                                properties(
                                        """
                                                server.servlet.session.cookie.name=fred
                                                server.servlet.session.cookie.path=/cookie-monster
                                                """,
                                        """
                                                server.servlet.session.cookie.name=fred
                                                """
                                ),
                                //language=yaml
                                yaml(
                                        """
                                                server:
                                                  servlet:
                                                    session:
                                                      cookie:
                                                        name: fred
                                                        path: /cookie-monster
                                                """,
                                        """
                                                server:
                                                  servlet:
                                                    session:
                                                      cookie:
                                                        name: fred
                                                """
                                )
                        )
                )
        );
    }

    @Test
    void deleteParentPropertyInProperties() {
        rewriteRun(
                spec -> spec.recipe(new DeleteSpringProperty("server.servlet.session.cookie")),
                mavenProject("project",
                        srcMainResources(
                                properties(
                                        """
                                                some=value
                                                server.servlet.session.cookie.name=fred
                                                server.servlet.session.cookie.path=/cookie-monster
                                                other=value
                                                """,
                                        """
                                                some=value
                                                other=value
                                                """
                                )
                        )
                )
        );
    }

    @Test
    void deleteIndexedChildrenInProperties() {
        rewriteRun(
                spec -> spec.recipe(new DeleteSpringProperty("management.endpoint.env.additional-keys-to-sanitize")),
                mavenProject("project",
                        srcMainResources(
                                properties(
                                        """
                                                some=value
                                                management.endpoint.env.additional-keys-to-sanitize[0]=password
                                                management.endpoint.env.additional-keys-to-sanitize[1]=secret
                                                management.endpoint.env.additional-keys-to-sanitize-extra=kept
                                                other=value
                                                """,
                                        """
                                                some=value
                                                management.endpoint.env.additional-keys-to-sanitize-extra=kept
                                                other=value
                                                """
                                )
                        )
                )
        );
    }

    @Test
    void deleteParentPropertyInYaml() {
        rewriteRun(
                spec -> spec.recipe(new DeleteSpringProperty("server.servlet.session.cookie")),
                mavenProject("project",
                        srcMainResources(
                                yaml(
                                        """
                                                some: value
                                                server:
                                                  servlet:
                                                    session:
                                                      cookie:
                                                        name: fred
                                                        path: /cookie-monster
                                                other: value
                                                """,
                                        """
                                                some: value
                                                other: value
                                                """
                                )
                        )
                )
        );
    }

    @Test
    void deleteParentPropertyInCoalescedYaml() {
        rewriteRun(
                spec -> spec.recipe(new DeleteSpringProperty("server.servlet.session.cookie")),
                mavenProject("project",
                        srcMainResources(
                                yaml(
                                        """
                                                some: value
                                                server.servlet.session.cookie.name: fred
                                                server.servlet.session.cookie.path: /cookie-monster
                                                other: value
                                                """,
                                        """
                                                some: value
                                                other: value
                                                """
                                )
                        )
                )
        );
    }

    @Test
    void deleteParentPropertyViaGlobAcrossFormats() {
        rewriteRun(
                spec -> spec.recipe(new DeleteSpringProperty("server.servlet.session.cookie.*")),
                mavenProject("project",
                        srcMainResources(
                                properties(
                                        """
                                                some=value
                                                server.servlet.session.cookie.name=fred
                                                server.servlet.session.cookie.path=/cookie-monster
                                                other=value
                                                """,
                                        """
                                                some=value
                                                other=value
                                                """
                                ),
                                yaml(
                                        """
                                                some: value
                                                server:
                                                  servlet:
                                                    session:
                                                      cookie:
                                                        name: fred
                                                        path: /cookie-monster
                                                other: value
                                                """,
                                        """
                                                some: value
                                                other: value
                                                """
                                ),
                                yaml(
                                        """
                                                some: value
                                                server.servlet.session.cookie.name: fred
                                                server.servlet.session.cookie.path: /cookie-monster
                                                other: value
                                                """,
                                        """
                                                some: value
                                                other: value
                                                """
                                )
                        )
                )
        );
    }

    @Test
    void doesNotModifyNonSpringYamlFiles() {
        rewriteRun(
                spec -> spec.recipe(new DeleteSpringProperty("on.push")),
                //language=yaml
                yaml(
                        """
                                name: CI workflow
                                on:
                                  push:
                                    branches:
                                      - main
                                  workflow_dispatch: {}

                                jobs:
                                  build:
                                    runs-on: ubuntu-latest
                                """
                )
        );
    }
}
