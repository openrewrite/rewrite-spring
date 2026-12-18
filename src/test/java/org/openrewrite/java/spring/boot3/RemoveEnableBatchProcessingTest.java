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

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.java;

class RemoveEnableBatchProcessingTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new RemoveEnableBatchProcessing())
          .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(),
            "spring-batch-core-4",
            "spring-beans-5",
            "spring-context-5",
            "spring-boot-autoconfigure-2.7"));
    }

    @DocumentExample
    @Test
    void removeSpringBatchAnnotation() {
        rewriteRun(
          //language=java
          java(
            """
              import org.springframework.batch.core.configuration.annotation.EnableBatchProcessing;
              import org.springframework.boot.autoconfigure.SpringBootApplication;

              @SpringBootApplication
              @EnableBatchProcessing
              public class Application {
              }
              """,
            """
              import org.springframework.boot.autoconfigure.SpringBootApplication;

              @SpringBootApplication
              public class Application {
              }
              """
          )
        );
    }

    @Test
    void removeFromConfigurationClassOnSpringBoot2() {
        rewriteRun(
          //language=java
          java(
            """
              import org.springframework.boot.autoconfigure.SpringBootApplication;

              @SpringBootApplication
              public class Application {
              }
              """
          ),
          //language=java
          java(
            """
              import org.springframework.batch.core.configuration.annotation.EnableBatchProcessing;
              import org.springframework.context.annotation.Configuration;

              @Configuration
              @EnableBatchProcessing
              public class BatchConfiguration {
              }
              """,
            """
              import org.springframework.context.annotation.Configuration;

              @Configuration
              public class BatchConfiguration {
              }
              """
          )
        );
    }

    @Nested
    class NoChange {

        @Test
        void configurationClassWithoutSpringBoot() {
            rewriteRun(
              //language=java
              java(
                """
                  import org.springframework.batch.core.configuration.annotation.EnableBatchProcessing;
                  import org.springframework.context.annotation.Configuration;

                  @Configuration
                  @EnableBatchProcessing
                  public class BatchConfiguration {
                  }
                  """
              )
            );
        }

        @Test
        void configurationClassExtendingBatchConfigurer() {
            rewriteRun(
              //language=java
              java(
                """
                  import org.springframework.boot.autoconfigure.SpringBootApplication;

                  @SpringBootApplication
                  public class Application {
                  }
                  """
              ),
              //language=java
              java(
                """
                  import org.springframework.batch.core.configuration.annotation.DefaultBatchConfigurer;
                  import org.springframework.batch.core.configuration.annotation.EnableBatchProcessing;
                  import org.springframework.context.annotation.Configuration;

                  @Configuration
                  @EnableBatchProcessing
                  public class BatchConfiguration extends DefaultBatchConfigurer {
                  }
                  """
              )
            );
        }

        @Test
        void configurationClassOnSpringBatch5() {
            rewriteRun(
              spec -> spec.parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(),
                "spring-batch-core-5",
                "spring-beans-6",
                "spring-context-6",
                "spring-boot-autoconfigure-3")),
              //language=java
              java(
                """
                  import org.springframework.boot.autoconfigure.SpringBootApplication;

                  @SpringBootApplication
                  public class Application {
                  }
                  """
              ),
              //language=java
              java(
                """
                  import org.springframework.batch.core.configuration.annotation.EnableBatchProcessing;
                  import org.springframework.context.annotation.Configuration;

                  @Configuration
                  @EnableBatchProcessing
                  public class BatchConfiguration {
                  }
                  """
              )
            );
        }

        @Test
        void keepAnnotationWithAttributes() {
            rewriteRun(
              //language=java
              java(
                """
                  import org.springframework.batch.core.configuration.annotation.EnableBatchProcessing;
                  import org.springframework.boot.autoconfigure.SpringBootApplication;

                  @SpringBootApplication
                  @EnableBatchProcessing(modular = true)
                  public class Application {
                  }
                  """
              )
            );
        }
    }
}
