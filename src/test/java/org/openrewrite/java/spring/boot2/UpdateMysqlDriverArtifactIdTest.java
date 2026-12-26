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
package org.openrewrite.java.spring.boot2;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junitpioneer.jupiter.SetSystemProperty;
import org.openrewrite.DocumentExample;
import org.openrewrite.Issue;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.openrewrite.gradle.Assertions.buildGradle;
import static org.openrewrite.gradle.toolingapi.Assertions.withToolingApi;
import static org.openrewrite.maven.Assertions.pomXml;

@Issue("https://github.com/openrewrite/rewrite-spring/issues/274")
class UpdateMysqlDriverArtifactIdTest implements RewriteTest {
    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipeFromResources("org.openrewrite.java.spring.boot2.UpgradeSpringBoot_2_5");
    }

    @Nested
    class Maven {
        @DocumentExample
        @Test
        void switchArtifactIdAndUpdateVersionNumber() {
            rewriteRun(
                    //language=xml
                    pomXml(
                            """
                                    <project>
                                      <modelVersion>4.0.0</modelVersion>
                                      <groupId>com.example</groupId>
                                      <artifactId>demo</artifactId>
                                      <version>0.0.1-SNAPSHOT</version>
                                      <dependencies>
                                        <dependency>
                                          <groupId>mysql</groupId>
                                          <artifactId>mysql-connector-java</artifactId>
                                          <version>8.0.30</version>
                                          <scope>runtime</scope>
                                        </dependency>
                                      </dependencies>
                                    </project>
                                    """,
                            """
                                    <project>
                                      <modelVersion>4.0.0</modelVersion>
                                      <groupId>com.example</groupId>
                                      <artifactId>demo</artifactId>
                                      <version>0.0.1-SNAPSHOT</version>
                                      <dependencies>
                                        <dependency>
                                          <groupId>com.mysql</groupId>
                                          <artifactId>mysql-connector-j</artifactId>
                                          <version>8.0.33</version>
                                          <scope>runtime</scope>
                                        </dependency>
                                      </dependencies>
                                    </project>
                                    """
                    ));
        }

        @Test
        void doNotPinWhenNotVersioned() {
            rewriteRun(
                    pomXml(
                            //language=xml
                            """
                                    <project>
                                      <modelVersion>4.0.0</modelVersion>
                                      <groupId>com.example</groupId>
                                      <artifactId>demo</artifactId>
                                      <version>0.0.1-SNAPSHOT</version>
                                      <parent>
                                        <groupId>org.springframework.boot</groupId>
                                        <artifactId>spring-boot-starter-parent</artifactId>
                                        <version>2.7.7</version>
                                        <relativePath/> <!-- lookup parent from repository -->
                                      </parent>
                                      <dependencies>
                                        <dependency>
                                          <groupId>mysql</groupId>
                                          <artifactId>mysql-connector-java</artifactId>
                                          <scope>runtime</scope>
                                        </dependency>
                                      </dependencies>
                                    </project>
                                    """,
                            spec -> spec.after(pom -> {
                                Matcher version = Pattern.compile("2.7.\\d+").matcher(pom);
                                assertThat(version.find()).describedAs("Expected 2.7.x in %s", pom).isTrue();
                                //language=xml
                                return """
                                        <project>
                                          <modelVersion>4.0.0</modelVersion>
                                          <groupId>com.example</groupId>
                                          <artifactId>demo</artifactId>
                                          <version>0.0.1-SNAPSHOT</version>
                                          <parent>
                                            <groupId>org.springframework.boot</groupId>
                                            <artifactId>spring-boot-starter-parent</artifactId>
                                            <version>%s</version>
                                            <relativePath/> <!-- lookup parent from repository -->
                                          </parent>
                                          <dependencies>
                                            <dependency>
                                              <groupId>com.mysql</groupId>
                                              <artifactId>mysql-connector-j</artifactId>
                                              <scope>runtime</scope>
                                            </dependency>
                                          </dependencies>
                                        </project>
                                        """.formatted(version.group(0));
                            })
                    )
            );
        }
    }

    @Issue("https://github.com/openrewrite/rewrite-spring/issues/375")
    @Nested
    class Gradle {

        @DocumentExample
        @Test
        void switchArtifactIdAndUpdateVersionNumber() {
            rewriteRun(spec -> spec.beforeRecipe(withToolingApi()),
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
                                        runtimeOnly 'mysql:mysql-connector-java:8.0.30'
                                    }
                                    tasks.withType(Test).configureEach {
                                        useJUnitPlatform()
                                    }
                                    """,
                            """
                                    plugins {
                                      id 'java'
                                    }

                                    repositories {
                                       mavenCentral()
                                    }

                                    dependencies {
                                        runtimeOnly 'com.mysql:mysql-connector-j:8.0.33'
                                    }
                                    tasks.withType(Test).configureEach {
                                        useJUnitPlatform()
                                    }
                                    """
                    )
            );
        }

        // Spring Boot 2 and dependency management 1.0 plugins use the `Upload` task, which Gradle 9 removed
        @SetSystemProperty(key = "org.openrewrite.test.gradleVersion", value = "8.14.5")
        @Test
        void pinWhenSpringBootDoesNotManageNewCoordinates() {
            rewriteRun(spec -> spec.beforeRecipe(withToolingApi()),
                    buildGradle(
                            //language=gradle
                            """
                                    plugins {
                                      id 'java'
                                      id 'org.springframework.boot' version '2.5.14'
                                      id 'io.spring.dependency-management' version '1.0.11.RELEASE'
                                    }

                                    repositories {
                                       mavenCentral()
                                    }

                                    dependencies {
                                        runtimeOnly 'mysql:mysql-connector-java'
                                    }
                                    tasks.withType(Test).configureEach {
                                        useJUnitPlatform()
                                    }
                                    """,
                            spec -> spec.after(gradle -> {
                                Matcher version = Pattern.compile("2\\.5\\.\\d+").matcher(gradle);
                                assertThat(version.find()).describedAs("Expected 2.5.x in %s", gradle).isTrue();
                                //language=gradle
                                return """
                                        plugins {
                                          id 'java'
                                          id 'org.springframework.boot' version '%s'
                                          id 'io.spring.dependency-management' version '1.0.15.RELEASE'
                                        }

                                        repositories {
                                           mavenCentral()
                                        }

                                        dependencies {
                                            runtimeOnly 'com.mysql:mysql-connector-j:8.0.33'
                                        }
                                        tasks.withType(Test).configureEach {
                                            useJUnitPlatform()
                                        }
                                        """.formatted(version.group());
                            })
                    )
            );
        }

        @SetSystemProperty(key = "org.openrewrite.test.gradleVersion", value = "8.14.5")
        @Test
        void doNotPinWhenSpringBootManagesNewCoordinates() {
            rewriteRun(spec -> spec.beforeRecipe(withToolingApi()),
                    //language=groovy
                    buildGradle(
                            """
                                    plugins {
                                      id 'java'
                                      id 'org.springframework.boot' version '2.7.18'
                                      id 'io.spring.dependency-management' version '1.0.15.RELEASE'
                                    }

                                    repositories {
                                       mavenCentral()
                                    }

                                    dependencies {
                                        runtimeOnly 'mysql:mysql-connector-java'
                                    }
                                    tasks.withType(Test).configureEach {
                                        useJUnitPlatform()
                                    }
                                    """,
                            """
                                    plugins {
                                      id 'java'
                                      id 'org.springframework.boot' version '2.7.18'
                                      id 'io.spring.dependency-management' version '1.0.15.RELEASE'
                                    }

                                    repositories {
                                       mavenCentral()
                                    }

                                    dependencies {
                                        runtimeOnly 'com.mysql:mysql-connector-j'
                                    }
                                    tasks.withType(Test).configureEach {
                                        useJUnitPlatform()
                                    }
                                    """
                    )
            );
        }
    }
}
