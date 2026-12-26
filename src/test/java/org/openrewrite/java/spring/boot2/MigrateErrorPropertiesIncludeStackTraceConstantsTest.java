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

import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.java;

class MigrateErrorPropertiesIncludeStackTraceConstantsTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipeFromResources("org.openrewrite.java.spring.boot2.UpgradeSpringBoot_2_3")
                .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(), "spring-boot-autoconfigure-2.3"));
    }

    @DocumentExample
    @Test
    void updateFieldAccessToRecommendedReplacements() {
        //language=java
        rewriteRun(
                java(
                        """
                                package org.test;

                                import org.springframework.boot.autoconfigure.web.ErrorProperties;

                                class Test {
                                    void methodA() {
                                        ErrorProperties.IncludeStacktrace value = ErrorProperties.IncludeStacktrace.ON_TRACE_PARAM;
                                    }
                                }
                                """,
                        """
                                package org.test;

                                import org.springframework.boot.autoconfigure.web.ErrorProperties;

                                class Test {
                                    void methodA() {
                                        ErrorProperties.IncludeStacktrace value = ErrorProperties.IncludeStacktrace.ON_PARAM;
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void doNotUpdateCurrentAPIs() {
        //language=java
        rewriteRun(
                java(
                        """
                                package org.test;

                                import org.springframework.boot.autoconfigure.web.ErrorProperties;

                                import static org.springframework.boot.autoconfigure.web.ErrorProperties.IncludeStacktrace.ALWAYS;

                                class Test {
                                    void methodA() {
                                        ErrorProperties.IncludeStacktrace doNotUpdate = ErrorProperties.IncludeStacktrace.NEVER;
                                    }
                                    void methodB() {
                                        ErrorProperties.IncludeStacktrace doNotUpdate = ALWAYS;
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void updateEnumAccessToRecommendedReplacements() {
        //language=java
        rewriteRun(
                java(
                        """
                                package org.test;

                                import org.springframework.boot.autoconfigure.web.ErrorProperties.IncludeStacktrace;

                                class Test {
                                    void methodA() {
                                        IncludeStacktrace value = IncludeStacktrace.ON_TRACE_PARAM;
                                    }
                                }
                                """,
                        """
                                package org.test;

                                import org.springframework.boot.autoconfigure.web.ErrorProperties;
                                import org.springframework.boot.autoconfigure.web.ErrorProperties.IncludeStacktrace;

                                class Test {
                                    void methodA() {
                                        IncludeStacktrace value = ErrorProperties.IncludeStacktrace.ON_PARAM;
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void updateStaticAccessToRecommendedReplacements() {
        //language=java
        rewriteRun(
                java(
                        """
                                package org.test;

                                import org.springframework.boot.autoconfigure.web.ErrorProperties.IncludeStacktrace;

                                import static org.springframework.boot.autoconfigure.web.ErrorProperties.IncludeStacktrace.ON_TRACE_PARAM;

                                class Test {
                                    void methodA() {
                                        IncludeStacktrace value = ON_TRACE_PARAM;
                                    }
                                }
                                """,
                        """
                                package org.test;

                                import org.springframework.boot.autoconfigure.web.ErrorProperties.IncludeStacktrace;

                                import static org.springframework.boot.autoconfigure.web.ErrorProperties.IncludeStacktrace.ON_PARAM;

                                class Test {
                                    void methodA() {
                                        IncludeStacktrace value = ON_PARAM;
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void updateFullyQualifiedTarget() {
        //language=java
        rewriteRun(
                java(
                        """
                                package org.test;

                                class Test {
                                    void methodA() {
                                        Object value = org.springframework.boot.autoconfigure.web.ErrorProperties.IncludeStacktrace.ON_TRACE_PARAM;
                                    }
                                }
                                """,
                        """
                                package org.test;

                                import org.springframework.boot.autoconfigure.web.ErrorProperties;

                                class Test {
                                    void methodA() {
                                        Object value = ErrorProperties.IncludeStacktrace.ON_PARAM;
                                    }
                                }
                                """
                )
        );
    }
}
