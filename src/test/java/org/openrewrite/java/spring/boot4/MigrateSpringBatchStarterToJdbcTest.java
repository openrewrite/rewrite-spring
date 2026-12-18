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
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.openrewrite.gradle.Assertions.buildGradle;
import static org.openrewrite.gradle.toolingapi.Assertions.withToolingApi;
import static org.openrewrite.java.Assertions.mavenProject;
import static org.openrewrite.maven.Assertions.pomXml;

class MigrateSpringBatchStarterToJdbcTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec
          .recipeFromResources("org.openrewrite.java.spring.boot4.UpgradeSpringBoot_4_0")
          .beforeRecipe(withToolingApi());
    }

    @DocumentExample
    @Test
    void mavenWithSpringBootParent() {
        rewriteRun(
          mavenProject("demo", pomXml(
            //language=xml
            """
              <project>
                <modelVersion>4.0.0</modelVersion>
                <parent>
                  <groupId>org.springframework.boot</groupId>
                  <artifactId>spring-boot-starter-parent</artifactId>
                  <version>3.5.0</version>
                </parent>
                <groupId>com.example</groupId>
                <artifactId>demo</artifactId>
                <version>0.0.1</version>
                <dependencies>
                  <dependency>
                    <groupId>org.springframework.boot</groupId>
                    <artifactId>spring-boot-starter-batch</artifactId>
                  </dependency>
                </dependencies>
              </project>
              """,
            spec -> spec.after(pom -> {
                assertThat(pom)
                  .contains("<artifactId>spring-boot-starter-batch-jdbc</artifactId>\n    </dependency>")
                  .doesNotContain("<artifactId>spring-boot-starter-batch</artifactId>")
                  .containsPattern("<version>4\\.0\\.\\d+</version>");
                return pom;
            })))
        );
    }

    @Test
    void gradleWithDependencyManagementPlugin() {
        rewriteRun(
          mavenProject("sample",
            //language=groovy
            buildGradle(
              """
                plugins {
                    id 'java'
                    id 'org.springframework.boot' version '3.4.1'
                    id 'io.spring.dependency-management' version '1.1.7'
                }
                repositories {
                    mavenCentral()
                }
                dependencies {
                    implementation 'org.springframework.boot:spring-boot-starter-batch'
                }
                """,
              spec -> spec.after(gradle ->
                assertThat(gradle)
                  .contains("'org.springframework.boot:spring-boot-starter-batch-jdbc'")
                  .doesNotContain("spring-boot-starter-batch'")
                  .actual())
            )
          )
        );
    }

    @Test
    void gradleWithExplicitVersion() {
        rewriteRun(
          mavenProject("sample",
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
                    implementation 'org.springframework.boot:spring-boot-starter-batch:3.4.1'
                }
                """,
              spec -> spec.after(gradle ->
                assertThat(gradle)
                  .containsPattern("spring-boot-starter-batch-jdbc:4\\.0\\.\\d+")
                  .doesNotContain("spring-boot-starter-batch:")
                  .actual())
            )
          )
        );
    }

    @Nested
    class NoChange {

        @Test
        void alreadyOnSpringBatch6() {
            rewriteRun(
              mavenProject("demo", pomXml(
                //language=xml
                """
                  <project>
                    <modelVersion>4.0.0</modelVersion>
                    <parent>
                      <groupId>org.springframework.boot</groupId>
                      <artifactId>spring-boot-starter-parent</artifactId>
                      <version>4.0.0</version>
                    </parent>
                    <groupId>com.example</groupId>
                    <artifactId>demo</artifactId>
                    <version>0.0.1</version>
                    <dependencies>
                      <dependency>
                        <groupId>org.springframework.boot</groupId>
                        <artifactId>spring-boot-starter-batch</artifactId>
                      </dependency>
                    </dependencies>
                  </project>
                  """,
                spec -> spec.after(pom -> {
                    assertThat(pom)
                      .contains("<artifactId>spring-boot-starter-batch</artifactId>")
                      .doesNotContain("spring-boot-starter-batch-jdbc");
                    return pom;
                })))
            );
        }
    }
}
