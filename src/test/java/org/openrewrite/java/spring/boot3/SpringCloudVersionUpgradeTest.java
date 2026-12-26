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
package org.openrewrite.java.spring.boot3;

import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.openrewrite.java.Assertions.mavenProject;
import static org.openrewrite.maven.Assertions.pomXml;

class SpringCloudVersionUpgradeTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec
                .recipeFromResources("org.openrewrite.java.spring.boot3.UpgradeSpringBoot_3_3");
    }

    @DocumentExample
    @Test
    void upgradeSpringCloudVersion() {
        rewriteRun(
                mavenProject("project",
                        //language=xml
                        pomXml(
                                """
                                        <project>
                                            <modelVersion>4.0.0</modelVersion>
                                            <groupId>com.example</groupId>
                                            <artifactId>fooservice</artifactId>
                                            <version>1.0-SNAPSHOT</version>
                                            <parent>
                                                <groupId>org.springframework.boot</groupId>
                                                <artifactId>spring-boot-starter-parent</artifactId>
                                                <version>2.2.2.RELEASE</version>
                                                <relativePath/>
                                            </parent>
                                            <properties>
                                                <java.version>11</java.version>
                                                <spring-cloud.version>Hoxton.SR9</spring-cloud.version>
                                                <mockito.version>2.18.3</mockito.version>
                                            </properties>
                                            <dependencyManagement>
                                                <dependencies>
                                                    <dependency>
                                                        <groupId>org.springframework.cloud</groupId>
                                                        <artifactId>spring-cloud-dependencies</artifactId>
                                                        <version>${spring-cloud.version}</version>
                                                        <type>pom</type>
                                                        <scope>import</scope>
                                                    </dependency>
                                                </dependencies>
                                            </dependencyManagement>
                                        </project>
                                        """,
                                spec -> spec.after(actual ->
                                        assertThat(actual)
                                                .containsPattern("<version>3.3.\\d+</version>")
                                                .containsPattern("<spring-cloud.version>2023.0.\\d+</spring-cloud.version>")
                                                // A stale mockito.version predating mockito-bom makes the imported BOM
                                                // unresolvable under Spring Boot 3.x; it must be removed so Spring Boot manages it.
                                                .doesNotContain("<mockito.version>")
                                                .actual())
                        )
                )
        );
    }
}
