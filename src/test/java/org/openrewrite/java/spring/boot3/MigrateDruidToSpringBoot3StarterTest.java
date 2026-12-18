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

import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.java;
import static org.openrewrite.maven.Assertions.pomXml;

class MigrateDruidToSpringBoot3StarterTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipeFromResources("org.openrewrite.java.spring.boot3.MigrateDruidToSpringBoot3Starter")
          .parser(JavaParser.fromJavaVersion().dependsOn(
            //language=java
            """
              package com.alibaba.druid.spring.boot.autoconfigure.properties;
              public class DruidStatProperties {
              }
              """
          ));
    }

    @DocumentExample
    @Test
    void migrateStarterSharingItsVersionPropertyWithDruid() {
        rewriteRun(
          //language=xml
          pomXml(
            """
              <project>
                <modelVersion>4.0.0</modelVersion>
                <groupId>com.example</groupId>
                <artifactId>demo</artifactId>
                <version>0.0.1-SNAPSHOT</version>
                <properties>
                  <druid.version>1.2.19</druid.version>
                </properties>
                <dependencies>
                  <dependency>
                    <groupId>com.alibaba</groupId>
                    <artifactId>druid-spring-boot-starter</artifactId>
                    <version>${druid.version}</version>
                  </dependency>
                  <dependency>
                    <groupId>com.alibaba</groupId>
                    <artifactId>druid</artifactId>
                    <version>${druid.version}</version>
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
                <properties>
                  <druid.version>1.2.20</druid.version>
                </properties>
                <dependencies>
                  <dependency>
                    <groupId>com.alibaba</groupId>
                    <artifactId>druid-spring-boot-3-starter</artifactId>
                    <version>${druid.version}</version>
                  </dependency>
                  <dependency>
                    <groupId>com.alibaba</groupId>
                    <artifactId>druid</artifactId>
                    <version>${druid.version}</version>
                  </dependency>
                </dependencies>
              </project>
              """
          )
        );
    }

    @Test
    void upgradeSpringBoot3StarterWithoutAutoConfigurationImports() {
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
                    <groupId>com.alibaba</groupId>
                    <artifactId>druid-spring-boot-3-starter</artifactId>
                    <version>1.2.18</version>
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
                    <groupId>com.alibaba</groupId>
                    <artifactId>druid-spring-boot-3-starter</artifactId>
                    <version>1.2.20</version>
                  </dependency>
                </dependencies>
              </project>
              """
          )
        );
    }

    @Test
    void moveImportsToSpringBoot3Package() {
        rewriteRun(
          //language=java
          java(
            """
              import com.alibaba.druid.spring.boot.autoconfigure.properties.DruidStatProperties;

              class RemoveDruidAdConfig {
                  String pattern(DruidStatProperties properties) {
                      return "druid";
                  }
              }
              """,
            """
              import com.alibaba.druid.spring.boot3.autoconfigure.properties.DruidStatProperties;

              class RemoveDruidAdConfig {
                  String pattern(DruidStatProperties properties) {
                      return "druid";
                  }
              }
              """
          )
        );
    }
}
