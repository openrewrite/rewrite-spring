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
package org.openrewrite.java.spring.http;

import org.junit.jupiter.api.Test;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.Issue;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.*;
import static org.openrewrite.maven.Assertions.pomXml;

class ReplaceLiteralsTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec
                .recipeFromResources("org.openrewrite.java.spring.boot3.ReplaceStringLiteralsWithConstants")
                .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(), "spring-web-6.2"));
    }

    @Issue("https://github.com/openrewrite/rewrite-spring/issues/325")
    @Test
    void shouldReplaceWithDirectDependency() {
        rewriteRun(
                mavenProject("project",
                        srcMainJava(
                                //language=Java
                                java("""
                                        import java.util.Map;
                                        import org.springframework.web.bind.annotation.GetMapping;
                                        import org.springframework.web.bind.annotation.RestController;

                                        @RestController
                                        class Foo {
                                            @GetMapping(path = "/foo", produces = "application/json")
                                            Map<String, Object> foo() {
                                                return Map.of("foo", "bar");
                                            }
                                        }
                                        """, """
                                        import java.util.Map;

                                        import org.springframework.http.MediaType;
                                        import org.springframework.web.bind.annotation.GetMapping;
                                        import org.springframework.web.bind.annotation.RestController;

                                        @RestController
                                        class Foo {
                                            @GetMapping(path = "/foo", produces = MediaType.APPLICATION_JSON_VALUE)
                                            Map<String, Object> foo() {
                                                return Map.of("foo", "bar");
                                            }
                                        }
                                        """),
                                //language=XML
                                pomXml("""
                                        <project>
                                            <parent>
                                                <groupId>org.springframework.boot</groupId>
                                                <artifactId>spring-boot-starter-parent</artifactId>
                                                <version>2.7.10</version>
                                                <relativePath/> <!-- lookup parent from repository -->
                                            </parent>
                                            <groupId>com.example</groupId>
                                            <artifactId>acme</artifactId>
                                            <version>0.0.1-SNAPSHOT</version>
                                            <dependencies>
                                                <dependency>
                                                    <groupId>org.springframework</groupId>
                                                    <artifactId>spring-web</artifactId>
                                                </dependency>
                                            </dependencies>
                                        </project>
                                        """
                                )
                        )
                )
        );
    }

    @Issue("https://github.com/openrewrite/rewrite-spring/issues/325")
    @Test
    void shouldReplaceWithTransitiveDependency() {
        rewriteRun(
                mavenProject("project",
                        srcMainJava(
                                //language=Java
                                java("""
                                        import java.util.Map;
                                        import org.springframework.web.bind.annotation.GetMapping;
                                        import org.springframework.web.bind.annotation.RestController;

                                        @RestController
                                        class Foo {
                                            @GetMapping(path = "/foo", produces = "application/json")
                                            Map<String, Object> foo() {
                                                return Map.of("foo", "bar");
                                            }
                                        }
                                        """, """
                                        import java.util.Map;

                                        import org.springframework.http.MediaType;
                                        import org.springframework.web.bind.annotation.GetMapping;
                                        import org.springframework.web.bind.annotation.RestController;

                                        @RestController
                                        class Foo {
                                            @GetMapping(path = "/foo", produces = MediaType.APPLICATION_JSON_VALUE)
                                            Map<String, Object> foo() {
                                                return Map.of("foo", "bar");
                                            }
                                        }
                                        """),
                                //language=XML
                                pomXml("""
                                        <project>
                                            <parent>
                                                <groupId>org.springframework.boot</groupId>
                                                <artifactId>spring-boot-starter-parent</artifactId>
                                                <version>2.7.10</version>
                                                <relativePath/> <!-- lookup parent from repository -->
                                            </parent>
                                            <groupId>com.example</groupId>
                                            <artifactId>acme</artifactId>
                                            <version>0.0.1-SNAPSHOT</version>
                                            <dependencies>
                                                <dependency>
                                                    <groupId>org.springframework.boot</groupId>
                                                    <artifactId>spring-boot-starter-web</artifactId>
                                                </dependency>
                                            </dependencies>
                                        </project>
                                        """
                                )
                        )
                )
        );
    }

    @Issue("https://github.com/openrewrite/rewrite-spring/issues/325")
    @Test
    void shouldNotReplaceWithoutDependency() {
        rewriteRun(
                mavenProject("project",
                        srcMainJava(
                                //language=Java
                                java("""
                                        import java.util.Map;

                                        class Foo {
                                            Map<String, Object> foo() {
                                                return Map.of("Accept", "application/json");
                                            }
                                        }
                                        """),
                                //language=XML
                                pomXml("""
                                        <project>
                                            <parent>
                                                <groupId>org.springframework.boot</groupId>
                                                <artifactId>spring-boot-starter-parent</artifactId>
                                                <version>2.7.10</version>
                                                <relativePath/> <!-- lookup parent from repository -->
                                            </parent>
                                            <groupId>com.example</groupId>
                                            <artifactId>acme</artifactId>
                                            <version>0.0.1-SNAPSHOT</version>
                                        </project>
                                        """
                                )
                        )
                )
        );
    }

    @Test
    void shouldNotReplaceInNonControllerClass() {
        rewriteRun(
                mavenProject("project",
                        srcMainJava(
                                //language=Java
                                java("""
                                        import java.util.Map;
                                        import org.springframework.web.bind.annotation.GetMapping;

                                        class Foo {
                                            @GetMapping(path = "/foo", produces = "application/json")
                                            Map<String, Object> foo() {
                                                return Map.of("Accept", "application/json");
                                            }
                                        }
                                        """),
                                //language=XML
                                pomXml("""
                                        <project>
                                            <parent>
                                                <groupId>org.springframework.boot</groupId>
                                                <artifactId>spring-boot-starter-parent</artifactId>
                                                <version>2.7.10</version>
                                                <relativePath/> <!-- lookup parent from repository -->
                                            </parent>
                                            <groupId>com.example</groupId>
                                            <artifactId>acme</artifactId>
                                            <version>0.0.1-SNAPSHOT</version>
                                            <dependencies>
                                                <dependency>
                                                    <groupId>org.springframework.boot</groupId>
                                                    <artifactId>spring-boot-starter-web</artifactId>
                                                </dependency>
                                            </dependencies>
                                        </project>
                                        """
                                )
                        )
                )
        );
    }

}
