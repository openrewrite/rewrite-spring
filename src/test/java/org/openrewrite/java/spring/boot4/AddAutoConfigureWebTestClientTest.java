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
package org.openrewrite.java.spring.boot4;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.java;

class AddAutoConfigureWebTestClientTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new AddAutoConfigureWebTestClient())
                .parser(JavaParser.fromJavaVersion()
                        .classpathFromResources(new InMemoryExecutionContext(),
                                "spring-boot-test-3.2",
                                "spring-beans-6")
                        .dependsOn(
                                """
                                        package org.springframework.test.web.reactive.server;
                                        public interface WebTestClient {
                                            interface MockServerSpec<B extends MockServerSpec<B>> {
                                                WebTestClient build();
                                            }
                                            static MockServerSpec<?> bindToServer() {
                                                return null;
                                            }
                                        }
                                        """,
                                """
                                        package org.springframework.boot.webtestclient.autoconfigure;
                                        public @interface AutoConfigureWebTestClient {}
                                        """,
                                """
                                        package org.springframework.boot.test.autoconfigure.web.reactive;
                                        public @interface AutoConfigureWebTestClient {
                                            String timeout() default "";
                                        }
                                        """));
    }

    @DocumentExample
    @Test
    void shouldAddAnnotationIfTypeIsUsed() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.springframework.boot.test.context.SpringBootTest;
                                import org.springframework.test.web.reactive.server.WebTestClient;

                                @SpringBootTest
                                class ExampleTest {
                                    WebTestClient webTestClient;
                                }
                                """,
                        """
                                import org.springframework.boot.test.context.SpringBootTest;
                                import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
                                import org.springframework.test.web.reactive.server.WebTestClient;

                                @AutoConfigureWebTestClient
                                @SpringBootTest
                                class ExampleTest {
                                    WebTestClient webTestClient;
                                }
                                """
                )
        );
    }

    @Nested
    class NoChange {

        @Test
        void shouldNotAddAnnotationIfNoWebTestClient() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    import org.springframework.boot.test.context.SpringBootTest;

                                    @SpringBootTest
                                    class ExampleTest {
                                    }
                                    """
                    )
            );
        }

        @Test
        void shouldNotAddAnnotationIfNoSpringBootTest() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    import org.springframework.test.web.reactive.server.WebTestClient;

                                    class ExampleTest {
                                        WebTestClient webTestClient;
                                    }
                                    """
                    )
            );
        }

        @Test
        void shouldNotAddAnnotationIfConfiguredManual() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    import org.springframework.test.web.reactive.server.WebTestClient;

                                    class ExampleTest {
                                        WebTestClient webTestClient;

                                        void setUp() {
                                            webTestClient = WebTestClient.bindToServer().build();
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void shouldNotAddAnnotationIfSpringBoot3AnnotationPresent() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    import org.springframework.beans.factory.annotation.Autowired;
                                    import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
                                    import org.springframework.boot.test.context.SpringBootTest;
                                    import org.springframework.test.web.reactive.server.WebTestClient;

                                    @AutoConfigureWebTestClient(timeout = "3600000")
                                    @SpringBootTest
                                    class CalendarApplicationTests {
                                        @Autowired
                                        WebTestClient webTestClient;
                                    }
                                    """
                    )
            );
        }
    }
}
