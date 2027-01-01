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
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.openrewrite.maven.Assertions.pomXml;

class UpgradeUapJavaForSnakeYaml2Test implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipeFromResources("org.openrewrite.java.spring.boot3.UpgradeUapJavaForSnakeYaml2");
    }

    @DocumentExample
    @Test
    void upgradeUapJavaInProperty() {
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
                  <uap-java.version>1.4.0</uap-java.version>
                </properties>
                <dependencies>
                  <dependency>
                    <groupId>com.github.ua-parser</groupId>
                    <artifactId>uap-java</artifactId>
                    <version>${uap-java.version}</version>
                  </dependency>
                </dependencies>
              </project>
              """,
            spec -> spec.after(pom -> assertThat(pom)
              .containsPattern("<uap-java.version>1\\.6\\.\\d+</uap-java.version>")
              .actual())
          )
        );
    }

    @Test
    void upgradeUapJava15() {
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
                    <groupId>com.github.ua-parser</groupId>
                    <artifactId>uap-java</artifactId>
                    <version>1.5.3</version>
                  </dependency>
                </dependencies>
              </project>
              """,
            spec -> spec.after(pom -> assertThat(pom)
              .containsPattern("<version>1\\.6\\.\\d+</version>")
              .actual())
          )
        );
    }
}
