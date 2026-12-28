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
package org.openrewrite.java.spring.boot3;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openrewrite.DocumentExample;
import org.openrewrite.Issue;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.openrewrite.maven.Assertions.pomXml;

@Issue("https://github.com/openrewrite/rewrite-spring/issues/1395")
class RemoveStaleAssertjVersionPropertyTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipeFromResources("org.openrewrite.java.spring.boot3.RemoveStaleAssertjVersionProperty");
    }

    @DocumentExample
    @Test
    void removePropertyThatManagedAssertjCoreUses() {
        rewriteRun(
          //language=xml
          pomXml(
            """
              <project>
                  <modelVersion>4.0.0</modelVersion>
                  <parent>
                      <groupId>org.springframework.boot</groupId>
                      <artifactId>spring-boot-starter-parent</artifactId>
                      <version>3.0.13</version>
                      <relativePath/>
                  </parent>
                  <groupId>com.example</groupId>
                  <artifactId>fooservice</artifactId>
                  <version>1.0-SNAPSHOT</version>
                  <properties>
                      <assertj.version>3.17.1</assertj.version>
                  </properties>
                  <dependencyManagement>
                      <dependencies>
                          <dependency>
                              <groupId>org.assertj</groupId>
                              <artifactId>assertj-core</artifactId>
                              <version>${assertj.version}</version>
                          </dependency>
                      </dependencies>
                  </dependencyManagement>
              </project>
              """,
            """
              <project>
                  <modelVersion>4.0.0</modelVersion>
                  <parent>
                      <groupId>org.springframework.boot</groupId>
                      <artifactId>spring-boot-starter-parent</artifactId>
                      <version>3.0.13</version>
                      <relativePath/>
                  </parent>
                  <groupId>com.example</groupId>
                  <artifactId>fooservice</artifactId>
                  <version>1.0-SNAPSHOT</version>
                  <dependencyManagement>
                      <dependencies>
                          <dependency>
                              <groupId>org.assertj</groupId>
                              <artifactId>assertj-core</artifactId>
                              <version>${assertj.version}</version>
                          </dependency>
                      </dependencies>
                  </dependencyManagement>
              </project>
              """
          )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"2.9.1", "3.9.0", "3.17.1", "3.23.1"})
    void removeVersionsPredatingAssertjBom(String version) {
        rewriteRun(
          //language=xml
          pomXml(
            """
              <project>
                  <modelVersion>4.0.0</modelVersion>
                  <parent>
                      <groupId>org.springframework.boot</groupId>
                      <artifactId>spring-boot-starter-parent</artifactId>
                      <version>3.0.13</version>
                      <relativePath/>
                  </parent>
                  <groupId>com.example</groupId>
                  <artifactId>fooservice</artifactId>
                  <version>1.0-SNAPSHOT</version>
                  <properties>
                      <assertj.version>%s</assertj.version>
                  </properties>
              </project>
              """.formatted(version),
            """
              <project>
                  <modelVersion>4.0.0</modelVersion>
                  <parent>
                      <groupId>org.springframework.boot</groupId>
                      <artifactId>spring-boot-starter-parent</artifactId>
                      <version>3.0.13</version>
                      <relativePath/>
                  </parent>
                  <groupId>com.example</groupId>
                  <artifactId>fooservice</artifactId>
                  <version>1.0-SNAPSHOT</version>
              </project>
              """
          )
        );
    }

    @Test
    void removedWhenUpgradingToSpringBoot31() {
        rewriteRun(
          spec -> spec.recipeFromResources("org.openrewrite.java.spring.boot3.UpgradeSpringBoot_3_1"),
          //language=xml
          pomXml(
            """
              <project>
                  <modelVersion>4.0.0</modelVersion>
                  <parent>
                      <groupId>org.springframework.boot</groupId>
                      <artifactId>spring-boot-starter-parent</artifactId>
                      <version>3.0.13</version>
                      <relativePath/>
                  </parent>
                  <groupId>com.example</groupId>
                  <artifactId>fooservice</artifactId>
                  <version>1.0-SNAPSHOT</version>
                  <properties>
                      <assertj.version>3.17.1</assertj.version>
                  </properties>
                  <dependencyManagement>
                      <dependencies>
                          <dependency>
                              <groupId>org.assertj</groupId>
                              <artifactId>assertj-core</artifactId>
                              <version>${assertj.version}</version>
                          </dependency>
                      </dependencies>
                  </dependencyManagement>
              </project>
              """,
            spec -> spec.after(actual ->
              assertThat(actual)
                .containsPattern("<version>3\\.1\\.\\d+</version>")
                .doesNotContain("<assertj.version>")
                .actual())
          )
        );
    }

    @Nested
    class NoChange {
        @ParameterizedTest
        @ValueSource(strings = {"3.24.0", "3.27.6", "4.0.0"})
        void versionsPublishedWithAssertjBom(String version) {
            rewriteRun(
              //language=xml
              pomXml(
                """
                  <project>
                      <modelVersion>4.0.0</modelVersion>
                      <parent>
                          <groupId>org.springframework.boot</groupId>
                          <artifactId>spring-boot-starter-parent</artifactId>
                          <version>3.0.13</version>
                          <relativePath/>
                      </parent>
                      <groupId>com.example</groupId>
                      <artifactId>fooservice</artifactId>
                      <version>1.0-SNAPSHOT</version>
                      <properties>
                          <assertj.version>%s</assertj.version>
                      </properties>
                  </project>
                  """.formatted(version)
              )
            );
        }

        @Test
        void propertyOfProjectImportingSpringBootBom() {
            // Not inherited from Spring Boot here, so the project's own `${assertj.version}` still needs it
            rewriteRun(
              //language=xml
              pomXml(
                """
                  <project>
                      <modelVersion>4.0.0</modelVersion>
                      <groupId>com.example</groupId>
                      <artifactId>fooservice</artifactId>
                      <version>1.0-SNAPSHOT</version>
                      <properties>
                          <assertj.version>3.17.1</assertj.version>
                      </properties>
                      <dependencyManagement>
                          <dependencies>
                              <dependency>
                                  <groupId>org.springframework.boot</groupId>
                                  <artifactId>spring-boot-dependencies</artifactId>
                                  <version>3.0.13</version>
                                  <type>pom</type>
                                  <scope>import</scope>
                              </dependency>
                              <dependency>
                                  <groupId>org.assertj</groupId>
                                  <artifactId>assertj-core</artifactId>
                                  <version>${assertj.version}</version>
                              </dependency>
                          </dependencies>
                      </dependencyManagement>
                  </project>
                  """
              )
            );
        }
    }
}
