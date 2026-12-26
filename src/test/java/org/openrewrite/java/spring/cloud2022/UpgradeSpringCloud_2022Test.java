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
package org.openrewrite.java.spring.cloud2022;

import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.java;

class UpgradeSpringCloud_2022Test implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipeFromResources("org.openrewrite.java.spring.cloud2022.UpgradeSpringCloud_2022")
                .parser(JavaParser.fromJavaVersion().dependsOn(
                        //language=java
                        """
                                package org.springframework.cloud.netflix.eureka;
                                public @interface EnableEurekaClient {}
                                """
                ));
    }

    @DocumentExample
    @Test
    void removeEnableEurekaClient() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.springframework.cloud.netflix.eureka.EnableEurekaClient;

                                @EnableEurekaClient
                                class Application {
                                }
                                """,
                        """
                                class Application {
                                }
                                """
                )
        );
    }
}
