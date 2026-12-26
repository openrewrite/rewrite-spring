/*
 * Copyright 2025 the original author or authors.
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openrewrite.DocumentExample;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static java.util.Objects.requireNonNull;
import static java.util.regex.Pattern.MULTILINE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.openrewrite.gradle.Assertions.buildGradle;
import static org.openrewrite.gradle.toolingapi.Assertions.withToolingApi;
import static org.openrewrite.java.Assertions.*;
import static org.openrewrite.maven.Assertions.pomXml;

class MigrateToModularStartersTest implements RewriteTest {
    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipeFromResource(
                "/META-INF/rewrite/spring-boot-40-modular-starters.yml",
                "org.openrewrite.java.spring.boot4.MigrateToModularStarters"
        ).parser(JavaParser.fromJavaVersion()
                .classpathFromResources(new InMemoryExecutionContext(),
                        "spring-boot-autoconfigure-3",
                        "spring-boot-3.5",
                        "spring-boot-test-3.2",
                        "spring-boot-test-autoconfigure-3",
                        "spring-beans-6",
                        "spring-context-6.2",
                        "spring-web-6.2",
                        "spring-core-6"));
    }

    @DocumentExample
    @Test
    void migrateLiquibaseToStarterInMaven() {
        rewriteRun(
                pomXml(
                        //language=xml
                        """
                                <project>
                                    <modelVersion>4.0.0</modelVersion>
                                    <groupId>org.example</groupId>
                                    <artifactId>example</artifactId>
                                    <version>1.0-SNAPSHOT</version>
                                    <dependencies>
                                        <dependency>
                                            <groupId>org.liquibase</groupId>
                                            <artifactId>liquibase-core</artifactId>
                                            <version>4.24.0</version>
                                        </dependency>
                                    </dependencies>
                                </project>
                                """,
                        spec -> spec.after(pom -> assertThat(pom)
                                .doesNotContain("<artifactId>liquibase-core</artifactId>")
                                .contains("<artifactId>spring-boot-starter-liquibase</artifactId>")
                                .containsPattern("<version>4\\.0\\.\\d+</version>")
                                .actual())
                )
        );
    }

    @Test
    void leavePluginDependenciesWhenDisabled() {
        rewriteRun(
                pomXml(
                        """
                                <project>
                                    <modelVersion>4.0.0</modelVersion>
                                    <groupId>org.example</groupId>
                                    <artifactId>example</artifactId>
                                    <version>1.0</version>
                                    <build>
                                        <plugins>
                                            <plugin>
                                                <groupId>org.liquibase</groupId>
                                                <artifactId>liquibase-maven-plugin</artifactId>
                                                <version>4.24.0</version>
                                                <dependencies>
                                                    <dependency>
                                                        <groupId>org.liquibase</groupId>
                                                        <artifactId>liquibase-core</artifactId>
                                                        <version>4.24.0</version>
                                                    </dependency>
                                                </dependencies>
                                            </plugin>
                                        </plugins>
                                    </build>
                                </project>
                                """
                )
        );
    }

    @Test
    void migrateSpringSecurityTestToStarterInMaven() {
        rewriteRun(
                //language=xml
                pomXml(
                        """
                                <project>
                                    <modelVersion>4.0.0</modelVersion>
                                    <groupId>org.example</groupId>
                                    <artifactId>example</artifactId>
                                    <version>1.0-SNAPSHOT</version>
                                    <dependencies>
                                        <dependency>
                                            <groupId>org.springframework.security</groupId>
                                            <artifactId>spring-security-test</artifactId>
                                            <version>6.0.0</version>
                                        </dependency>
                                    </dependencies>
                                </project>
                                """,
                        spec -> spec.after(pom -> assertThat(pom)
                                .doesNotContain("<artifactId>spring-security-test</artifactId>")
                                .contains("<artifactId>spring-boot-starter-security-test</artifactId>")
                                .containsPattern("<version>4\\.0\\.\\d+</version>")
                                .actual())
                )
        );
    }

    @Test
    void migrateSpringKakfaToStarterInMaven() {
        rewriteRun(
                //language=xml
                pomXml(
                        """
                                <project>
                                    <modelVersion>4.0.0</modelVersion>
                                    <groupId>org.example</groupId>
                                    <artifactId>example</artifactId>
                                    <version>1.0-SNAPSHOT</version>
                                    <dependencies>
                                        <dependency>
                                            <groupId>org.springframework.kafka</groupId>
                                            <artifactId>spring-kafka</artifactId>
                                            <version>3.3.0</version>
                                        </dependency>
                                    </dependencies>
                                </project>
                                """,
                        spec -> spec.after(pom -> assertThat(pom)
                                .doesNotContain("<artifactId>spring-kafka</artifactId>")
                                .contains("<artifactId>spring-boot-starter-kafka</artifactId>")
                                .containsPattern("<version>4\\.0\\.\\d+</version>")
                                .actual())
                )
        );
    }

    @Test
    void migrateSpringBootPersistencePackages() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.boot.autoconfigure.domain.EntityScan;

                                @Configuration
                                @EntityScan("x.y.z")
                                class PersistenceConfig {
                                }
                                """
                ,
                        """
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.boot.persistence.autoconfigure.EntityScan;

                                @Configuration
                                @EntityScan("x.y.z")
                                class PersistenceConfig {
                                }
                                """
                )
        );
    }

    @Nested
    class RestClientStarter {

        @Test
        void addRestClientStarterIfRestTemplateIsUsed() {
            rewriteRun(
                    mavenProject("project",
                            //language=xml
                            pomXml(
                                    """
                                            <project>
                                                <modelVersion>4.0.0</modelVersion>
                                                <groupId>org.example</groupId>
                                                <artifactId>example</artifactId>
                                                <version>1.0-SNAPSHOT</version>
                                                <dependencies>
                                                </dependencies>
                                            </project>
                                            """,
                                    spec -> spec.after(pom -> assertThat(pom)
                                            .contains("<artifactId>spring-boot-starter-restclient</artifactId>")
                                            .containsPattern("<version>4\\.0\\.\\d+</version>")
                                            .actual())
                            ),
                            srcMainJava(
                                    //language=java
                                    java(
                                            """
                                                    import org.springframework.web.client.RestTemplate;

                                                    class A {
                                                        private RestTemplate rest;
                                                    }
                                                    """
                                    )
                            )
                    )
            );
        }

        @Test
        void addRestClientStarterIfRestClientIsUsed() {
            rewriteRun(
                    mavenProject("project",
                            //language=xml
                            pomXml(
                                    """
                                            <project>
                                                <modelVersion>4.0.0</modelVersion>
                                                <groupId>org.example</groupId>
                                                <artifactId>example</artifactId>
                                                <version>1.0-SNAPSHOT</version>
                                                <dependencies>
                                                </dependencies>
                                            </project>
                                            """,
                                    spec -> spec.after(pom -> assertThat(pom)
                                            .contains("<artifactId>spring-boot-starter-restclient</artifactId>")
                                            .containsPattern("<version>4\\.0\\.\\d+</version>")
                                            .actual())
                            ),
                            srcMainJava(
                                    //language=java
                                    java(
                                            """
                                                    import org.springframework.web.client.RestClient;

                                                    class A {
                                                        private RestClient rest;
                                                    }
                                                    """
                                    )
                            )
                    )
            );
        }

        @Test
        void addRestClientStarterIfRestTemplateBuilderIsUsed() {
            rewriteRun(
                    mavenProject("project",
                            //language=xml
                            pomXml(
                                    """
                                            <project>
                                                <modelVersion>4.0.0</modelVersion>
                                                <groupId>org.example</groupId>
                                                <artifactId>example</artifactId>
                                                <version>1.0-SNAPSHOT</version>
                                                <dependencies>
                                                </dependencies>
                                            </project>
                                            """,
                                    spec -> spec.after(pom -> assertThat(pom)
                                            .contains("<artifactId>spring-boot-starter-restclient</artifactId>")
                                            .containsPattern("<version>4\\.0\\.\\d+</version>")
                                            .actual())
                            ),
                            srcMainJava(
                                    //language=java
                                    java(
                                            """
                                                    import org.springframework.boot.web.client.RestTemplateBuilder;

                                                    class A {
                                                        private RestTemplateBuilder restBuilder;
                                                    }
                                                    """,
                                            """
                                                    import org.springframework.boot.restclient.RestTemplateBuilder;

                                                    class A {
                                                        private RestTemplateBuilder restBuilder;
                                                    }
                                                    """
                                    )
                            )
                    )
            );
        }
    }

    @Test
    void addRestTestClientTestDependencyIfTestRestTemplateIsUsedForTest() {
        rewriteRun(
                mavenProject("project",
                        //language=xml
                        pomXml(
                                """
                                        <project>
                                            <modelVersion>4.0.0</modelVersion>
                                            <groupId>org.example</groupId>
                                            <artifactId>example</artifactId>
                                            <version>1.0-SNAPSHOT</version>
                                            <dependencies>
                                            </dependencies>
                                        </project>
                                        """,
                                spec -> spec.after(pom -> assertThat(pom)
                                        .contains("<artifactId>spring-boot-resttestclient</artifactId>")
                                        .contains("<scope>test</scope>")
                                        .containsPattern("<version>4\\.0\\.\\d+</version>")
                                        .actual())
                        ),
                        srcTestJava(
                                //language=java
                                java(
                                        """
                                                import org.springframework.boot.test.web.client.TestRestTemplate;

                                                class A {
                                                    private TestRestTemplate rest;
                                                }
                                                """,
                                        """
                                                import org.springframework.boot.resttestclient.TestRestTemplate;

                                                class A {
                                                    private TestRestTemplate rest;
                                                }
                                                """
                                )
                        )
                )
        );
    }

    @Nested
    class WebFluxTestSlice {

        @Test
        void addWebFluxTestStarterIfWebFluxTestIsUsedForTest() {
            rewriteRun(
                    mavenProject("project",
                            //language=xml
                            pomXml(
                                    """
                                            <project>
                                                <modelVersion>4.0.0</modelVersion>
                                                <groupId>org.example</groupId>
                                                <artifactId>example</artifactId>
                                                <version>1.0-SNAPSHOT</version>
                                                <dependencies>
                                                </dependencies>
                                            </project>
                                            """,
                                    spec -> spec.after(pom -> assertThat(pom)
                                            .contains("<artifactId>spring-boot-starter-webflux-test</artifactId>")
                                            .contains("<scope>test</scope>")
                                            .containsPattern("<version>4\\.0\\.\\d+</version>")
                                            .actual())
                            ),
                            srcTestJava(
                                    //language=java
                                    java(
                                            """
                                                    import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;

                                                    @WebFluxTest
                                                    class GreetingControllerTest {
                                                    }
                                                    """,
                                            """
                                                    import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest;

                                                    @WebFluxTest
                                                    class GreetingControllerTest {
                                                    }
                                                    """
                                    )
                            )
                    )
            );
        }

        @Test
        void addWebFluxTestStarterIfAutoConfigureWebFluxIsUsedForTest() {
            rewriteRun(
                    mavenProject("project",
                            //language=xml
                            pomXml(
                                    """
                                            <project>
                                                <modelVersion>4.0.0</modelVersion>
                                                <groupId>org.example</groupId>
                                                <artifactId>example</artifactId>
                                                <version>1.0-SNAPSHOT</version>
                                                <dependencies>
                                                </dependencies>
                                            </project>
                                            """,
                                    spec -> spec.after(pom -> assertThat(pom)
                                            .contains("<artifactId>spring-boot-starter-webflux-test</artifactId>")
                                            .contains("<scope>test</scope>")
                                            .containsPattern("<version>4\\.0\\.\\d+</version>")
                                            .actual())
                            ),
                            srcTestJava(
                                    //language=java
                                    java(
                                            """
                                                    import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebFlux;

                                                    @AutoConfigureWebFlux
                                                    class GreetingIntegrationTest {
                                                    }
                                                    """,
                                            """
                                                    import org.springframework.boot.webflux.test.autoconfigure.AutoConfigureWebFlux;

                                                    @AutoConfigureWebFlux
                                                    class GreetingIntegrationTest {
                                                    }
                                                    """
                                    )
                            )
                    )
            );
        }

        @Test
        void doesNotAddWebFluxTestStarterForAutoConfigureWebTestClientUsage() {
            rewriteRun(
                    mavenProject("project",
                            //language=xml
                            pomXml(
                                    """
                                            <project>
                                                <modelVersion>4.0.0</modelVersion>
                                                <groupId>org.example</groupId>
                                                <artifactId>example</artifactId>
                                                <version>1.0-SNAPSHOT</version>
                                                <dependencies>
                                                </dependencies>
                                            </project>
                                            """
                            ),
                            srcTestJava(
                                    //language=java
                                    java(
                                            """
                                                    import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;

                                                    @AutoConfigureWebTestClient
                                                    class ApiIntegrationTest {
                                                    }
                                                    """,
                                            """
                                                    import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;

                                                    @AutoConfigureWebTestClient
                                                    class ApiIntegrationTest {
                                                    }
                                                    """
                                    )
                            )
                    )
            );
        }

        @Test
        void migrateWebFluxTestSliceTypes() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebFlux;
                                    import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTypeExcludeFilter;

                                    @AutoConfigureWebFlux
                                    class GreetingIntegrationTest {
                                        WebFluxTypeExcludeFilter filter;
                                    }
                                    """,
                            """
                                    import org.springframework.boot.webflux.test.autoconfigure.AutoConfigureWebFlux;
                                    import org.springframework.boot.webflux.test.autoconfigure.WebFluxTypeExcludeFilter;

                                    @AutoConfigureWebFlux
                                    class GreetingIntegrationTest {
                                        WebFluxTypeExcludeFilter filter;
                                    }
                                    """
                    )
            );
        }
    }

    @Nested
    class MigrateActuateHealthPackage implements RewriteTest {
        @Override
        public void defaults(RecipeSpec spec) {
            spec.recipeFromResource(
                    "/META-INF/rewrite/spring-boot-40-modular-starters.yml",
                    "org.openrewrite.java.spring.boot4.MigrateToModularStarters"
            ).parser(JavaParser.fromJavaVersion()
                    .classpathFromResources(new InMemoryExecutionContext(),
                            "spring-boot-actuator-3.4",
                            "spring-boot-actuator-autoconfigure-3.4"));
        }

        @Test
        void migrateActuateHealthToHealthContributor() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    import org.springframework.boot.actuate.health.AbstractHealthIndicator;
                                    import org.springframework.boot.actuate.health.Health;
                                    import org.springframework.boot.actuate.health.HealthIndicator;
                                    import org.springframework.boot.actuate.health.HealthEndpoint;

                                    class MyHealthIndicator extends AbstractHealthIndicator {
                                        @Override
                                        protected void doHealthCheck(Health.Builder builder) {
                                            builder.up().build();
                                        }

                                        HealthEndpoint healthEndpoint;
                                    }
                                    """,
                            """
                                    import org.springframework.boot.health.contributor.AbstractHealthIndicator;
                                    import org.springframework.boot.health.contributor.Health;
                                    import org.springframework.boot.health.contributor.HealthIndicator;
                                    import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;

                                    class MyHealthIndicator extends AbstractHealthIndicator {
                                        @Override
                                        protected void doHealthCheck(Health.Builder builder) {
                                            builder.up().build();
                                        }

                                        HealthEndpoint healthEndpoint;
                                    }
                                    """
                    )
            );
        }

        @Test
        void migrateHealthRegistryTypes() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    import org.springframework.boot.actuate.health.HealthContributorRegistry;

                                    class MyRegistry {
                                        HealthContributorRegistry registry;
                                    }
                                    """,
                            """
                                    import org.springframework.boot.health.registry.HealthContributorRegistry;

                                    class MyRegistry {
                                        HealthContributorRegistry registry;
                                    }
                                    """
                    )
            );
        }

        @Test
        void migrateHealthEndpointTypes() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    import org.springframework.boot.actuate.health.HealthEndpointGroups;
                                    import org.springframework.boot.actuate.health.StatusAggregator;

                                    class MyEndpoint {
                                        HealthEndpointGroups groups;
                                        StatusAggregator aggregator;
                                    }
                                    """,
                            """
                                    import org.springframework.boot.health.actuate.endpoint.HealthEndpointGroups;
                                    import org.springframework.boot.health.actuate.endpoint.StatusAggregator;

                                    class MyEndpoint {
                                        HealthEndpointGroups groups;
                                        StatusAggregator aggregator;
                                    }
                                    """
                    )
            );
        }

        @Test
        void migrateCompositeHealthAndHealthComponentToDescriptors() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    import org.springframework.boot.actuate.health.CompositeHealth;
                                    import org.springframework.boot.actuate.health.HealthComponent;
                                    import org.springframework.boot.actuate.health.HealthEndpoint;

                                    import java.util.HashMap;
                                    import java.util.Map;

                                    class HealthController {
                                        HealthEndpoint endpoint;

                                        Map<String, Object> health() {
                                            HealthComponent health = endpoint.health();
                                            Map<String, Object> body = new HashMap<>();
                                            if (health instanceof CompositeHealth composite) {
                                                body.put("components", composite.getComponents());
                                            }
                                            return body;
                                        }
                                    }
                                    """,
                            """
                                    import org.springframework.boot.health.actuate.endpoint.CompositeHealthDescriptor;
                                    import org.springframework.boot.health.actuate.endpoint.HealthDescriptor;
                                    import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;

                                    import java.util.HashMap;
                                    import java.util.Map;

                                    class HealthController {
                                        HealthEndpoint endpoint;

                                        Map<String, Object> health() {
                                            HealthDescriptor health = endpoint.health();
                                            Map<String, Object> body = new HashMap<>();
                                            if (health instanceof CompositeHealthDescriptor composite) {
                                                body.put("components", composite.getComponents());
                                            }
                                            return body;
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void migrateEndpointRequest() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    import org.springframework.boot.actuate.autoconfigure.security.servlet.EndpointRequest;

                                    class A {
                                        void m() {
                                            Object o = EndpointRequest.toAnyEndpoint();
                                        }
                                    }
                                    """,
                            """
                                    import org.springframework.boot.security.autoconfigure.actuate.web.servlet.EndpointRequest;

                                    class A {
                                        void m() {
                                            Object o = EndpointRequest.toAnyEndpoint();
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void migrateGetHealthMethodRenaming() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    import org.springframework.boot.actuate.health.Health;
                                    import org.springframework.boot.actuate.health.HealthIndicator;

                                    class MyHealthIndicator implements HealthIndicator {
                                        @Override
                                        public Health health() {
                                            return Health.up().build();
                                        }

                                        @Override
                                        public Health getHealth(boolean includeDetails) {
                                            return health();
                                        }

                                        Health check(MyHealthIndicator mine, HealthIndicator any) {
                                            mine.getHealth(true);
                                            return any.getHealth(false);
                                        }
                                    }
                                    """,
                            """
                                    import org.springframework.boot.health.contributor.Health;
                                    import org.springframework.boot.health.contributor.HealthIndicator;

                                    class MyHealthIndicator implements HealthIndicator {
                                        @Override
                                        public Health health() {
                                            return Health.up().build();
                                        }

                                        @Override
                                        public Health health(boolean includeDetails) {
                                            return health();
                                        }

                                        Health check(MyHealthIndicator mine, HealthIndicator any) {
                                            mine.health(true);
                                            return any.health(false);
                                        }
                                    }
                                    """
                    )
            );
        }

    }

    @Nested
    class MigrateAutoconfigurePackages {
        @Test
        void migrateSecurityPropertiesConstants() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    import org.springframework.boot.autoconfigure.security.SecurityProperties;

                                    class A {
                                        private final int basicOrder = SecurityProperties.BASIC_AUTH_ORDER;
                                        private final int defaultOrder = SecurityProperties.DEFAULT_FILTER_ORDER;
                                    }
                                    """,
                            """
                                    import org.springframework.boot.security.autoconfigure.web.servlet.SecurityFilterProperties;

                                    class A {
                                        private final int basicOrder = SecurityFilterProperties.BASIC_AUTH_ORDER;
                                        private final int defaultOrder = SecurityFilterProperties.DEFAULT_FILTER_ORDER;
                                    }
                                    """
                    )
            );
        }

        @Test
        void migrateSecurityAutoConfiguration() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;

                                    class A {
                                        Class<?> c = SecurityAutoConfiguration.class;
                                    }
                                    """,
                            """
                                    import org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration;

                                    class A {
                                        Class<?> c = SecurityAutoConfiguration.class;
                                    }
                                    """
                    )
            );
        }

        @Test
        void migrateSpringBootWebtestclient() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    import java.util.Collections;
                                    import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
                                    import org.springframework.boot.test.autoconfigure.web.reactive.SpringBootWebTestClientBuilderCustomizer;
                                    import org.springframework.boot.test.autoconfigure.web.reactive.WebTestClientAutoConfiguration;
                                    import org.springframework.boot.test.web.reactive.server.WebTestClientBuilderCustomizer;

                                    @AutoConfigureWebTestClient
                                    class WebClientTest {
                                        private final WebTestClientAutoConfiguration webTestClientAutoConfiguration = new WebTestClientAutoConfiguration();
                                        private final SpringBootWebTestClientBuilderCustomizer springBootWebTestClientBuilderCustomizer = new SpringBootWebTestClientBuilderCustomizer(Collections.emptyList());
                                        private final WebTestClientBuilderCustomizer webTestClientBuilderCustomizer = builder -> {};
                                    }
                                    """
                    ,
                            """
                                    import java.util.Collections;
                                    import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
                                    import org.springframework.boot.webtestclient.autoconfigure.SpringBootWebTestClientBuilderCustomizer;
                                    import org.springframework.boot.webtestclient.autoconfigure.WebTestClientAutoConfiguration;
                                    import org.springframework.boot.webtestclient.autoconfigure.WebTestClientBuilderCustomizer;

                                    @AutoConfigureWebTestClient
                                    class WebClientTest {
                                        private final WebTestClientAutoConfiguration webTestClientAutoConfiguration = new WebTestClientAutoConfiguration();
                                        private final SpringBootWebTestClientBuilderCustomizer springBootWebTestClientBuilderCustomizer = new SpringBootWebTestClientBuilderCustomizer(Collections.emptyList());
                                        private final WebTestClientBuilderCustomizer webTestClientBuilderCustomizer = builder -> {};
                                    }
                                    """
                    )
            );
        }
    }

    @Test
    void flywayStarterOmitsVersionWhenManagedByParent() {
        rewriteRun(
                spec -> spec.recipeFromResources("org.openrewrite.java.spring.boot4.UpgradeSpringBoot_4_0"),
                mavenProject("parent",
                        //language=xml
                        pomXml(
                                """
                                        <project>
                                            <modelVersion>4.0.0</modelVersion>
                                            <parent>
                                                <groupId>org.springframework.boot</groupId>
                                                <artifactId>spring-boot-starter-parent</artifactId>
                                                <version>3.5.13</version>
                                                <relativePath/>
                                            </parent>
                                            <groupId>com.example</groupId>
                                            <artifactId>parent</artifactId>
                                            <version>${revision}</version>
                                            <packaging>pom</packaging>
                                            <properties>
                                                <revision>1.0.0-SNAPSHOT</revision>
                                            </properties>
                                            <modules>
                                                <module>app</module>
                                            </modules>
                                        </project>
                                        """,
                                spec -> spec.after(pom ->
                                        assertThat(pom).containsPattern("<version>4\\.0\\.\\d+</version>").actual())
                        ),
                        mavenProject("app",
                                srcMainJava(
                                        //language=java
                                        java(
                                                """
                                                        package com.example;
                                                        class App {
                                                            String s = "";
                                                        }
                                                        """
                                        )
                                ),
                                //language=xml
                                pomXml(
                                        """
                                                <project>
                                                    <modelVersion>4.0.0</modelVersion>
                                                    <parent>
                                                        <groupId>com.example</groupId>
                                                        <artifactId>parent</artifactId>
                                                        <version>${revision}</version>
                                                    </parent>
                                                    <artifactId>app</artifactId>
                                                    <dependencies>
                                                        <dependency>
                                                            <groupId>org.flywaydb</groupId>
                                                            <artifactId>flyway-database-postgresql</artifactId>
                                                        </dependency>
                                                    </dependencies>
                                                </project>
                                                """,
                                        spec -> spec.after(pom ->
                                                assertThat(pom)
                                                        .contains("<artifactId>spring-boot-starter-flyway</artifactId>")
                                                        .doesNotContainPattern("spring-boot-starter-flyway</artifactId>\\s*<version>")
                                                        .actual())
                                )
                        )
                )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"flyway-database-postgresql", "flyway-mysql"})
    void addFlywayStarterWhenDependencyPresent(String artifactId) {
        rewriteRun(
                mavenProject("sample",
                        pomXml(
                                """
                                        <project>
                                          <modelVersion>4.0.0</modelVersion>
                                          <groupId>org.sample</groupId>
                                          <artifactId>sample</artifactId>
                                          <version>1.0.0</version>
                                          <packaging>pom</packaging>
                                          <modules>
                                            <module>sample-module</module>
                                          </modules>
                                        </project>
                                        """
                        ),
                        mavenProject("sample-module",
                                srcMainJava(
                                        java(
                                                """
                                                        class AnyClass {
                                                            String s = "";
                                                        }
                                                        """
                                        )
                                ),
                                pomXml(
                                        """
                                                <project>
                                                  <modelVersion>4.0.0</modelVersion>
                                                  <parent>
                                                      <groupId>org.sample</groupId>
                                                      <artifactId>sample</artifactId>
                                                      <version>1.0.0</version>
                                                  </parent>
                                                  <artifactId>sample-module</artifactId>
                                                  <dependencies>
                                                    <dependency>
                                                      <groupId>org.flywaydb</groupId>
                                                      <artifactId>%s</artifactId>
                                                      <version>10.0.0</version>
                                                    </dependency>
                                                  </dependencies>
                                                </project>
                                                """.formatted(artifactId),
                                        spec -> spec.after(pom -> assertThat(pom)
                                                .contains("<groupId>org.flywaydb</groupId>")
                                                .contains("<artifactId>%s</artifactId>".formatted(artifactId))
                                                .contains("<artifactId>spring-boot-starter-flyway</artifactId>")
                                                .containsPattern("<version>4\\.0\\.\\d+</version>")
                                                .actual())
                                )
                        )
                )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"flyway-database-postgresql", "flyway-mysql"})
    void addFlywayStarterWhenGradleDependencyPresent(String artifactId) {
        rewriteRun(
                spec -> spec.beforeRecipe(withToolingApi()),
                mavenProject("sample",
                        srcMainJava(
                                java(
                                        """
                                                class AnyClass {
                                                    String s = "";
                                                }
                                                """
                                )
                        ),
                        //language=groovy
                        buildGradle(
                                """
                                        plugins {
                                            id 'java'
                                            id 'org.springframework.boot' version '3.4.1'
                                        }
                                        repositories {
                                            mavenCentral()
                                        }
                                        dependencies {
                                            implementation('org.flywaydb:%s:10.0.0')
                                        }
                                        """.formatted(artifactId),
                                spec -> spec.after(gradle -> assertThat(gradle)
                                        .contains("implementation('org.flywaydb:%s:10.0.0')".formatted(artifactId))
                                        .contains("org.springframework.boot:spring-boot-starter-flyway")
                                        .containsPattern("4\\.0\\.\\d+")
                                        .actual())
                        )
                )
        );
    }

    @Test
    void addJdbcStarterWhenSb3JdbcAutoconfigurePackageIsUsed() {
        rewriteRun(
                mavenProject("app",
                        //language=xml
                        pomXml(
                                """
                                        <project>
                                            <modelVersion>4.0.0</modelVersion>
                                            <groupId>org.example</groupId>
                                            <artifactId>example</artifactId>
                                            <version>1.0-SNAPSHOT</version>
                                            <dependencies>
                                                <dependency>
                                                    <groupId>org.springframework.boot</groupId>
                                                    <artifactId>spring-boot-autoconfigure</artifactId>
                                                    <version>3.3.0</version>
                                                </dependency>
                                            </dependencies>
                                        </project>
                                        """,
                                spec -> spec.after(pom -> assertThat(pom)
                                        .contains("<artifactId>spring-boot-starter-jdbc</artifactId>")
                                        .containsPattern("<version>4\\.0\\.\\d+</version>")
                                        .actual())
                        ),
                        srcMainJava(
                                //language=java
                                java(
                                        """
                                                import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;

                                                class Config {
                                                    Class<?> cfg = DataSourceAutoConfiguration.class;
                                                }
                                                """,
                                        """
                                                import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;

                                                class Config {
                                                    Class<?> cfg = DataSourceAutoConfiguration.class;
                                                }
                                                """
                                )
                        )
                )
        );
    }

    @Test
    void addHibernateModuleWhenSb3OrmJpaAutoconfigurePackageIsUsed() {
        rewriteRun(
                mavenProject("app",
                        //language=xml
                        pomXml(
                                """
                                        <project>
                                            <modelVersion>4.0.0</modelVersion>
                                            <groupId>org.example</groupId>
                                            <artifactId>example</artifactId>
                                            <version>1.0-SNAPSHOT</version>
                                            <dependencies>
                                                <dependency>
                                                    <groupId>org.springframework.boot</groupId>
                                                    <artifactId>spring-boot-autoconfigure</artifactId>
                                                    <version>3.3.0</version>
                                                </dependency>
                                            </dependencies>
                                        </project>
                                        """,
                                spec -> spec.after(pom -> assertThat(pom)
                                        .contains("<artifactId>spring-boot-hibernate</artifactId>")
                                        .containsPattern("<version>4\\.0\\.\\d+</version>")
                                        .actual())
                        ),
                        srcMainJava(
                                //language=java
                                java(
                                        """
                                                import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;

                                                class Config {
                                                    Class<?> cfg = HibernateJpaAutoConfiguration.class;
                                                }
                                                """,
                                        """
                                                import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;

                                                class Config {
                                                    Class<?> cfg = HibernateJpaAutoConfiguration.class;
                                                }
                                                """
                                )
                        )
                )
        );
    }

    @Test
    void migrateOrmJpaTestPackageSplit() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.springframework.boot.test.autoconfigure.orm.jpa.AutoConfigureTestEntityManager;
                                import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
                                import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
                                import org.springframework.boot.test.autoconfigure.orm.jpa.AutoConfigureDataJpa;

                                @DataJpaTest
                                @AutoConfigureDataJpa
                                @AutoConfigureTestEntityManager
                                class A {
                                    TestEntityManager entityManager;
                                }
                                """,
                        """
                                import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
                                import org.springframework.boot.jpa.test.autoconfigure.AutoConfigureTestEntityManager;
                                import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
                                import org.springframework.boot.data.jpa.test.autoconfigure.AutoConfigureDataJpa;

                                @DataJpaTest
                                @AutoConfigureDataJpa
                                @AutoConfigureTestEntityManager
                                class A {
                                    TestEntityManager entityManager;
                                }
                                """
                )
        );
    }

    @Nested
    class AddModularStarterDependenciesOnly implements RewriteTest {
        @Override
        public void defaults(RecipeSpec spec) {
            spec.recipeFromResource(
                    "/META-INF/rewrite/spring-boot-40-modular-starters.yml",
                    "org.openrewrite.java.spring.boot4.AddModularStarterDependencies"
            ).parser(JavaParser.fromJavaVersion()
                    .classpathFromResources(new InMemoryExecutionContext(),
                            "spring-boot-autoconfigure-3",
                            "spring-boot-3.5",
                            "spring-boot-test-3.2",
                            "spring-boot-test-autoconfigure-3",
                            "spring-beans-6",
                            "spring-context-6.2",
                            "spring-web-6.2",
                            "spring-core-6"));
        }

        @Test
        void addsStarterWithoutRelocatingPackages() {
            rewriteRun(
                    mavenProject("app",
                            //language=xml
                            pomXml(
                                    """
                                            <project>
                                                <modelVersion>4.0.0</modelVersion>
                                                <groupId>org.example</groupId>
                                                <artifactId>example</artifactId>
                                                <version>1.0-SNAPSHOT</version>
                                                <dependencies>
                                                    <dependency>
                                                        <groupId>org.springframework.boot</groupId>
                                                        <artifactId>spring-boot-autoconfigure</artifactId>
                                                        <version>3.3.0</version>
                                                    </dependency>
                                                </dependencies>
                                            </project>
                                            """,
                                    spec -> spec.after(pom -> assertThat(pom)
                                            .contains("<artifactId>spring-boot-starter-jdbc</artifactId>")
                                            .containsPattern("<version>4\\.0\\.\\d+</version>")
                                            .actual())
                            ),
                            srcMainJava(
                                    //language=java
                                    java(
                                            """
                                                    import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;

                                                    class Config {
                                                        Class<?> cfg = DataSourceAutoConfiguration.class;
                                                    }
                                                    """
                                    )
                            )
                    )
            );
        }
    }

    @Test
    void everyGateNamesAPreRenameNamespace() throws Exception {
        var yaml = new String(requireNonNull(getClass().getResourceAsStream(
                "/META-INF/rewrite/spring-boot-40-modular-starters.yml")).readAllBytes(), StandardCharsets.UTF_8);

        var postRenameNamespaces = new ArrayList<String>();
        Matcher relocations = Pattern.compile("^\\s+(?:newPackageName|newFullyQualifiedTypeName): (\\S+)$", MULTILINE).matcher(yaml);
        while (relocations.find()) {
            postRenameNamespaces.add(relocations.group(1));
        }
        assertThat(postRenameNamespaces).isNotEmpty();

        String addDependencies = Arrays.stream(yaml.split("(?m)^---$"))
                .filter(doc -> doc.contains("name: org.openrewrite.java.spring.boot4.AddModularStarterDependencies\n"))
                .findFirst()
                .orElseThrow();

        Matcher gates = Pattern.compile("^\\s+onlyIfUsing: (\\S+)$", MULTILINE).matcher(addDependencies);
        var gateCount = 0;
        while (gates.find()) {
            gateCount++;
            String gate = gates.group(1).replaceAll("\\.\\*$", "");
            assertThat(postRenameNamespaces)
                    .as("`onlyIfUsing: %s` is gated on a post-rename namespace, so it can never match: " +
                            "AddDependency's scan sees the LST as it was before MigrateAutoconfigurePackages ran", gate)
                    .noneMatch(relocated -> gate.equals(relocated) || gate.startsWith(relocated + "."));
        }
        assertThat(gateCount).isNotZero();
    }
}
