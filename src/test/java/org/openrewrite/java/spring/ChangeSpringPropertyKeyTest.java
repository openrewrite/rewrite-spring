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
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.Issue;
import org.openrewrite.java.JavaParser;
import org.openrewrite.kotlin.KotlinParser;
import org.openrewrite.test.RewriteTest;

import java.util.List;
import java.util.Map;

import static org.openrewrite.java.Assertions.*;
import static org.openrewrite.kotlin.Assertions.kotlin;
import static org.openrewrite.properties.Assertions.properties;
import static org.openrewrite.yaml.Assertions.yaml;

class ChangeSpringPropertyKeyTest implements RewriteTest {
    @DocumentExample
    @Test
    void changeLastKey() {
        rewriteRun(
                spec -> spec.recipe(new ChangeSpringPropertyKey("server.servlet-path", "server.servlet.path", null)),
                mavenProject("project",
                        srcMainResources(
                                properties(
                                        """
                                                server.servlet-path=/tmp/my-server-path
                                                """,
                                        """
                                                server.servlet.path=/tmp/my-server-path
                                                """,
                                        spec -> spec.path("application.properties")
                                ),
                                //language=yaml
                                yaml(
                                        """
                                                server:
                                                  servlet-path: /tmp/my-server-path
                                                """,
                                        """
                                                server:
                                                  servlet:
                                                    path: /tmp/my-server-path
                                                """
                                ))
                )
        //language=properties
        );
    }

    @Test
    void changePropertyPath() {
        rewriteRun(
                spec -> spec.recipe(new ChangeSpringPropertyKey("session.cookie.path", "servlet.session.cookie.path", null)),
                mavenProject("project",
                        srcMainResources(
                                //language=properties
                                properties(
                                        """
                                                session.cookie.path=/cookie-monster
                                                """,
                                        """
                                                servlet.session.cookie.path=/cookie-monster
                                                """
                                ),
                                //language=yaml
                                yaml(
                                        """
                                                server:
                                                  port: 8888
                                                session:
                                                  cookie:
                                                    path: /tmp/my-server-path
                                                """,
                                        """
                                                server:
                                                  port: 8888
                                                servlet:
                                                  session:
                                                    cookie:
                                                      path: /tmp/my-server-path
                                                """
                                )
                        )));
    }


    @Test
    void subproperties() {
        rewriteRun(
                spec -> spec.recipe(new ChangeSpringPropertyKey("spring.resources", "spring.web.resources", null)),
                mavenProject("project",
                        srcMainResources(
                                //language=properties
                                properties(
                                        """
                                                spring.resources.chain.strategy.content.enabled= true
                                                spring.resources.chain.strategy.content.paths= /foo/**, /bar/**
                                                """,
                                        """
                                                spring.web.resources.chain.strategy.content.enabled= true
                                                spring.web.resources.chain.strategy.content.paths= /foo/**, /bar/**
                                                """
                                ),
                                //language=yaml
                                yaml(
                                        """
                                                spring:
                                                  resources:
                                                    chain:
                                                      strategy:
                                                        content:
                                                          enabled: true
                                                          paths:
                                                            - /foo/**
                                                            - /bar/**
                                                """,
                                        """
                                                spring:
                                                  web:
                                                    resources:
                                                      chain:
                                                        strategy:
                                                          content:
                                                            enabled: true
                                                            paths:
                                                              - /foo/**
                                                              - /bar/**
                                                """
                                )
                        )));
    }

    @Test
    void keyThatOnlySharesPrefixIsNotChanged() {
        rewriteRun(
                spec -> spec.recipe(new ChangeSpringPropertyKey("spring.cloud.gateway.proxy", "spring.cloud.gateway.proxy-exchange.webmvc", null))
                        .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(), "spring-beans-5", "spring-boot-autoconfigure-2.7")),
                mavenProject("project",
                        srcMainResources(
                                //language=properties
                                properties(
                                        """
                                                spring.cloud.gateway.proxy.auto-forward=foo
                                                spring.cloud.gateway.proxy-timeout=5s
                                                """,
                                        """
                                                spring.cloud.gateway.proxy-exchange.webmvc.auto-forward=foo
                                                spring.cloud.gateway.proxy-timeout=5s
                                                """
                                )
                        ),
                        //language=java
                        java(
                                """
                                        import org.springframework.beans.factory.annotation.Value;
                                        import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

                                        @ConditionalOnProperty(name = "spring.cloud.gateway.proxy-timeout")
                                        class MyConfiguration {
                                            @Value("${spring.cloud.gateway.proxy-timeout}")
                                            private String timeout;
                                        }
                                        """
                        )
                )
        );
    }

    @Issue("https://github.com/openrewrite/rewrite-spring/issues/1107")
    @Test
    void nestYamlMappings() {
        rewriteRun(
                spec -> spec.recipe(new ChangeSpringPropertyKey("org.test.property", "org.test2.property", null)),
                mavenProject("project",
                        srcMainResources(
                                //language=yaml
                                yaml(
                                        """
                                                org:
                                                  test:
                                                    property: false
                                                """,
                                        """
                                                org:
                                                  test2:
                                                    property: false
                                                """,
                                        spec -> spec.path("application.yml")
                                )
                        )
                )
        );
    }

    @Issue("https://github.com/openrewrite/rewrite-spring/issues/1107")
    @Test
    void nestYamlMappingsWithMultipleSubproperties() {
        rewriteRun(
                spec -> spec.recipe(new ChangeSpringPropertyKey("ezpaas.oauth2.client.cps", "ezpaas.oauth2.restclient.cps", null)),
                mavenProject("project",
                        srcMainResources(
                                //language=yaml
                                yaml(
                                        """
                                                ezpaas:
                                                  oauth2:
                                                    client:
                                                      cps:
                                                        token-relay: false
                                                        token-uri: https://localhost.com/v1
                                                        client-secret: my-secret-key
                                                """,
                                        """
                                                ezpaas:
                                                  oauth2:
                                                    restclient:
                                                      cps:
                                                        token-relay: false
                                                        token-uri: https://localhost.com/v1
                                                        client-secret: my-secret-key
                                                """,
                                        spec -> spec.path("application.yml")
                                )
                        )
                )
        );
    }

    @Issue("https://github.com/openrewrite/rewrite-spring/issues/581")
    @Test
    void keepFlattenedYamlFlat() {
        rewriteRun(
                spec -> spec.recipe(new ChangeSpringPropertyKey("spring.resources", "spring.web.resources", null)),
                mavenProject("project",
                        srcMainResources(
                                //language=yaml
                                yaml(
                                        """
                                                spring.resources.chain.strategy.content.enabled: true
                                                spring.resources.chain.strategy.content.paths:
                                                  - /foo/**
                                                  - /bar/**
                                                """,
                                        """
                                                spring.web.resources.chain.strategy.content.enabled: true
                                                spring.web.resources.chain.strategy.content.paths:
                                                  - /foo/**
                                                  - /bar/**
                                                """,
                                        spec -> spec.path("application.yml")
                                ),
                                //language=yaml
                                yaml(
                                        """
                                                spring:
                                                  resources.chain.strategy.content.enabled: true
                                                """,
                                        """
                                                spring:
                                                  web.resources.chain.strategy.content.enabled: true
                                                """,
                                        spec -> spec.path("application-dev.yml")
                                )
                        )
                )
        );
    }

    @Test
    void avoidRegenerativeChangesInYaml() {
        rewriteRun(
                spec -> spec.recipe(new ChangeSpringPropertyKey("logging.file", "logging.file.name", null)),
                mavenProject("project",
                        srcMainResources(
                                properties(
                                        """
                                                logging.file = foo.txt
                                                """,
                                        """
                                                logging.file.name = foo.txt
                                                """
                                ),
                                properties(
                                        """
                                                logging.file.name = foo.txt
                                                """
                                ),
                                yaml(
                                        """
                                                logging:
                                                  file: foo.txt
                                                """,
                                        """
                                                logging:
                                                  file:
                                                    name: foo.txt
                                                """
                                ),
                                yaml(
                                        """
                                                logging.file: foo.txt
                                                """,
                                        """
                                                logging.file.name: foo.txt
                                                """
                                ),
                                yaml(
                                        """
                                                logging:
                                                  file:
                                                    name: foo.txt
                                                """
                                ),
                                yaml(
                                        """
                                                logging.file.name: foo.txt
                                                """
                                )
                        )
                )
        );
    }

    @Issue("https://github.com/openrewrite/rewrite-spring/issues/432")
    @Test
    void loggingFileSubproperties() {
        rewriteRun(
                spec -> spec.recipeFromResource("/META-INF/rewrite/spring-boot-22-properties.yml", "org.openrewrite.java.spring.boot2.SpringBootProperties_2_2"),
                mavenProject("project",
                        srcMainResources(
                                properties("""
                                        logging.file.max-size=10MB
                                        logging.file.max-history=10
                                        logging.path=${user.home}/some-folder
                                        """, """
                                        logging.file.max-size=10MB
                                        logging.file.max-history=10
                                        logging.file.path=${user.home}/some-folder
                                        """
                                )
                        )
                )
        );
    }

    @Issue("https://github.com/openrewrite/rewrite-spring/issues/1027")
    @Test
    void redisSslBooleanStillRenamed() {
        rewriteRun(
                spec -> spec.recipeFromResource("/META-INF/rewrite/spring-boot-31-properties.yml", "org.openrewrite.java.spring.boot3.SpringBootProperties_3_1"),
                mavenProject("project",
                        srcMainResources(
                                //language=properties
                                properties(
                                        """
                                                spring.data.redis.ssl=true
                                                spring.cassandra.ssl=true
                                                """,
                                        """
                                                spring.data.redis.ssl.enabled=true
                                                spring.cassandra.ssl.enabled=true
                                                """
                                ),
                                //language=yaml
                                yaml(
                                        """
                                                spring:
                                                  data:
                                                    redis:
                                                      ssl: true
                                                  cassandra:
                                                    ssl: true
                                                """,
                                        """
                                                spring:
                                                  data:
                                                    redis:
                                                      ssl:
                                                        enabled: true
                                                  cassandra:
                                                    ssl:
                                                      enabled: true
                                                """
                                )
                        )
                )
        );
    }

    @Issue("https://github.com/openrewrite/rewrite-spring/issues/436")
    @Test
    void loggingFileSubpropertiesYaml() {
        rewriteRun(
                spec -> spec.recipeFromResource("/META-INF/rewrite/spring-boot-22-properties.yml", "org.openrewrite.java.spring.boot2.SpringBootProperties_2_2"),
                mavenProject("project",
                        srcMainResources(
                                yaml(
                                        """
                                                logging:
                                                  file:
                                                    max-history: 10
                                                    max-size: 10MB
                                                  level:
                                                    org: INFO
                                                  path: ${user.home}/some-folder
                                                """,
                                        """
                                                logging:
                                                  file:
                                                    max-history: 10
                                                    max-size: 10MB
                                                    path: ${user.home}/some-folder
                                                  level:
                                                    org: INFO
                                                """
                                ),
                                yaml(
                                        """
                                                logging.file.max-history: 10
                                                logging.file.max-size: 10MB
                                                """
                                ),
                                yaml(
                                        """
                                                logging:
                                                  file: app.log
                                                """,
                                        """
                                                logging:
                                                  file:
                                                    name: app.log
                                                """
                                )
                        )
                )
        );
    }

    @Issue("https://github.com/openrewrite/rewrite-spring/issues/231")
    @Test
    void changeValueAnnotation() {
        rewriteRun(
                spec -> spec.recipe(new ChangeSpringPropertyKey("server.servlet-path", "server.servlet.path", List.of("foo")))
                        .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(), "spring-beans-5")),
                java(
                        """
                                import org.springframework.beans.factory.annotation.Value;

                                class MyConfiguration {
                                    @Value("${server.servlet-path.foo.bar} ${server.servlet-path.bar}")
                                    private String servletPath;

                                    @Value("${server.servlet-path.foo:/\\\\{foo\\\\}} ${server.servlet-path.bar:/\\\\{bar\\\\}}")
                                    private String servletPathWithDefault;

                                    @Value("${server.servlet-path}/api")
                                    private String apiPath;
                                }
                                """,
                        """
                                import org.springframework.beans.factory.annotation.Value;

                                class MyConfiguration {
                                    @Value("${server.servlet-path.foo.bar} ${server.servlet.path.bar}")
                                    private String servletPath;

                                    @Value("${server.servlet-path.foo:/\\\\{foo\\\\}} ${server.servlet.path.bar:/\\\\{bar\\\\}}")
                                    private String servletPathWithDefault;

                                    @Value("${server.servlet.path}/api")
                                    private String apiPath;
                                }
                                """
                )
        );
    }

    @Issue("https://github.com/openrewrite/rewrite-spring/issues/231")
    @Test
    void changeConditionalOnPropertyAnnotation() {
        rewriteRun(
                spec -> spec.recipe(new ChangeSpringPropertyKey("foo", "bar", List.of("baz")))
                        .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(), "spring-boot-autoconfigure-2.7")),
                java(
                        """
                                import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

                                class MyConfiguration {
                                    @ConditionalOnProperty(name = "foo", havingValue = "true")
                                    public String foo() {
                                        return "foo";
                                    }

                                    @ConditionalOnProperty(name = "foo.foo", havingValue = "true")
                                    public String fooFoo() {
                                        return "foo.foo";
                                    }

                                    @ConditionalOnProperty(name = "foo.bar", havingValue = "true")
                                    public String fooBar() {
                                        return "foo.bar";
                                    }

                                    @ConditionalOnProperty(name = "foo.baz", havingValue = "true")
                                    public String fooBaz() {
                                        return "foo.baz";
                                    }

                                    @ConditionalOnProperty(name = "foo.bazes", havingValue = "true")
                                    public String fooBazes() {
                                        return "foo.bazes";
                                    }
                                }
                                """,
                        """
                                import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

                                class MyConfiguration {
                                    @ConditionalOnProperty(name = "bar", havingValue = "true")
                                    public String foo() {
                                        return "foo";
                                    }

                                    @ConditionalOnProperty(name = "bar.foo", havingValue = "true")
                                    public String fooFoo() {
                                        return "foo.foo";
                                    }

                                    @ConditionalOnProperty(name = "bar.bar", havingValue = "true")
                                    public String fooBar() {
                                        return "foo.bar";
                                    }

                                    @ConditionalOnProperty(name = "foo.baz", havingValue = "true")
                                    public String fooBaz() {
                                        return "foo.baz";
                                    }

                                    @ConditionalOnProperty(name = "bar.bazes", havingValue = "true")
                                    public String fooBazes() {
                                        return "foo.bazes";
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void changeTestAnnotationWithImplicityLiteralProperty() {
        rewriteRun(
                spec -> spec.recipe(new ChangeSpringPropertyKey("server.servlet-path", "server.servlet.path", List.of("foo")))
                        .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(), "spring-boot-test-3.2")),
                java(
                        """
                                import org.springframework.boot.test.context.SpringBootTest;

                                @SpringBootTest("server.servlet-path=/")
                                class SomeTest {}
                                """,
                        """
                                import org.springframework.boot.test.context.SpringBootTest;

                                @SpringBootTest("server.servlet.path=/")
                                class SomeTest {}
                                """
                )
        );
    }

    @Test
    void changeTestAnnotationWithLiteralProperty() {
        rewriteRun(
                spec -> spec.recipe(new ChangeSpringPropertyKey("server.servlet-path", "server.servlet.path", List.of("foo")))
                        .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(), "spring-boot-test-3.2")),
                java(
                        """
                                import org.springframework.boot.test.context.SpringBootTest;

                                @SpringBootTest(properties = "server.servlet-path=/")
                                class SomeTest {}
                                """,
                        """
                                import org.springframework.boot.test.context.SpringBootTest;

                                @SpringBootTest(properties = "server.servlet.path=/")
                                class SomeTest {}
                                """
                )
        );
    }

    @Test
    void changeTestAnnotationWithArrayProperties() {
        rewriteRun(
                spec -> spec.recipe(new ChangeSpringPropertyKey("server.servlet-path", "server.servlet.path", List.of("foo")))
                        .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(), "spring-boot-test-3.2")),
                java(
                        """
                                import org.springframework.boot.test.context.SpringBootTest;

                                @SpringBootTest(properties = { "server.servlet-path=/", "server.servlet-path.foo=/foo" })
                                class SomeTest {}
                                """,
                        """
                                import org.springframework.boot.test.context.SpringBootTest;

                                @SpringBootTest(properties = { "server.servlet.path=/", "server.servlet-path.foo=/foo" })
                                class SomeTest {}
                                """
                )
        );
    }

    @Test
    void changeTestAnnotationWithImplicitArrayProperties() {
        rewriteRun(
                spec -> spec.recipe(new ChangeSpringPropertyKey("server.servlet-path", "server.servlet.path", List.of("foo")))
                        .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(), "spring-boot-test-3.2")),
                java(
                        """
                                import org.springframework.boot.test.context.SpringBootTest;

                                @SpringBootTest({ "server.servlet-path=/", "server.servlet-path.foo=/foo" })
                                class SomeTest {}
                                """,
                        """
                                import org.springframework.boot.test.context.SpringBootTest;

                                @SpringBootTest({ "server.servlet.path=/", "server.servlet-path.foo=/foo" })
                                class SomeTest {}
                                """
                )
        );
    }

    @Test
    void supportKotlinAnnotations() {
        rewriteRun(
                spec -> spec
                        .recipe(
                                new ChangeSpringPropertyKey("spring.data.redis.ssl.enabled", "some.other.key.enabled", List.of()))
                        .parser(KotlinParser.builder().classpathFromResources(new InMemoryExecutionContext(), "spring-beans-5", "spring-boot-test-3.2", "spring-boot-autoconfigure-2.7")),
                kotlin(
                        """
                                import org.springframework.beans.factory.annotation.Value
                                import org.springframework.boot.test.context.SpringBootTest
                                import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty

                                @SpringBootTest({ "spring.data.redis.ssl.enabled=true" })
                                @ConditionalOnProperty(name = ["spring.data.redis.ssl.enabled"], havingValue = "true")
                                class MyConfiguration {
                                    @Value("\\${spring.data.redis.ssl.enabled:false}")
                                    private val useSSl: Boolean = false
                                }
                                """,
                        """
                                import org.springframework.beans.factory.annotation.Value
                                import org.springframework.boot.test.context.SpringBootTest
                                import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty

                                @SpringBootTest({ "some.other.key.enabled=true" })
                                @ConditionalOnProperty(name = ["some.other.key.enabled"], havingValue = "true")
                                class MyConfiguration {
                                    @Value("\\${some.other.key.enabled:false}")
                                    private val useSSl: Boolean = false
                                }
                                """
                )
        );
    }

    @Test
    void withOptionsAfterVisitorWasBuilt() {
        var original = new ChangeSpringPropertyKey("server.servlet-path", "server.servlet.path", null);
        original.getVisitor(new SpringConfigFiles());
        rewriteRun(
                spec -> spec.recipe(original.withOptions(Map.of("oldPropertyKey", "server.context-path", "newPropertyKey", "server.servlet.context-path"))),
                mavenProject("project",
                        srcMainResources(
                                properties(
                                        """
                                                server.context-path=/ctx
                                                server.servlet-path=/tmp/my-server-path
                                                """,
                                        """
                                                server.servlet.context-path=/ctx
                                                server.servlet-path=/tmp/my-server-path
                                                """,
                                        spec -> spec.path("application.properties")
                                )
                        )
                )
        );
    }

    @Nested
    class NoChange {

        @Test
        void except() {
            rewriteRun(
                    spec -> spec.recipe(new ChangeSpringPropertyKey("spring.profiles", "spring.config.activate.on-profile", List.of("active", "default", "group", "include"))),
                    mavenProject("project",
                            srcMainResources(
                                    //language=properties
                                    properties(
                                            """
                                                    spring.profiles.group.local= local-security, local-db
                                                    """
                                    ),
                                    //language=yaml
                                    yaml(
                                            """
                                                    spring:
                                                      profiles:
                                                        group:
                                                          local:
                                                            - local-security
                                                            - local-db
                                                    """
                                    )
                            )
                    )
            );
        }

        @Issue("https://github.com/openrewrite/rewrite-spring/issues/1027")
        @Test
        void redisSslBundleNotMangled() {
            rewriteRun(
                    spec -> spec.recipeFromResource("/META-INF/rewrite/spring-boot-31-properties.yml", "org.openrewrite.java.spring.boot3.SpringBootProperties_3_1"),
                    mavenProject("project",
                            srcMainResources(
                                    //language=properties
                                    properties(
                                            """
                                                    spring.data.redis.ssl.bundle=redis
                                                    spring.cassandra.ssl.bundle=cassandra
                                                    """
                                    ),
                                    //language=yaml
                                    yaml(
                                            """
                                                    spring:
                                                      data:
                                                        redis:
                                                          ssl:
                                                            bundle: redis
                                                      cassandra:
                                                        ssl:
                                                          bundle: cassandra
                                                    """
                                    )
                            )
                    )
            );
        }

        @Issue("https://github.com/openrewrite/rewrite-spring/issues/1280")
        @Test
        void cassandraSslVerifyHostnameNotMangled() {
            rewriteRun(
                    spec -> spec.recipeFromResource("/META-INF/rewrite/spring-boot-31-properties.yml", "org.openrewrite.java.spring.boot3.SpringBootProperties_3_1"),
                    mavenProject("project",
                            srcMainResources(
                                    //language=properties
                                    properties(
                                            """
                                                    spring.cassandra.ssl.verify-hostname=false
                                                    """
                                    ),
                                    //language=yaml
                                    yaml(
                                            """
                                                    spring:
                                                      cassandra:
                                                        ssl:
                                                          verify-hostname: false
                                                    """
                                    )
                            )
                    )
            );
        }

        @Test
        void avoidRegenerativeChangesInAnnotation() {
            rewriteRun(
                    spec -> spec
                            .recipe(
                                    new ChangeSpringPropertyKey("spring.data.redis.ssl", "spring.data.redis.ssl.enabled", List.of()))
                            .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(),
                                    "spring-beans-5",
                                    "spring-boot-test-3.2",
                                    "spring-boot-autoconfigure-2.7")),
                    java(
                            """
                                    import org.springframework.beans.factory.annotation.Value;
                                    import org.springframework.boot.test.context.SpringBootTest;
                                    import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

                                    @SpringBootTest({ "spring.data.redis.ssl.enabled=true" })
                                    @ConditionalOnProperty(name = "spring.data.redis.ssl.enabled", havingValue = "true")
                                    class MyConfiguration {
                                        @Value("${spring.data.redis.ssl.enabled:false}")
                                        private boolean redisSslEnabled;
                                    }
                                    """
                    )
            );
        }
    }
}
