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
import org.openrewrite.java.tree.J;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.openrewrite.java.Assertions.java;

@SuppressWarnings("rawtypes")
class PreciseBeanTypeTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new PreciseBeanType())
          .parser(JavaParser.fromJavaVersion()
            .classpathFromResources(new InMemoryExecutionContext(), "spring-context-5.+", "spring-boot-3.5"));
    }

    @DocumentExample
    @Test
    void simplestCase() {
        //language=java
        rewriteRun(
          java(
            """
              import org.springframework.context.annotation.Bean;
              import java.util.List;
              import java.util.ArrayList;

              class A {
                  @Bean
                  List bean1() {
                      return new ArrayList();
                  }
              }
              """,
            """
              import org.springframework.context.annotation.Bean;
              import java.util.ArrayList;

              class A {
                  @Bean
                  ArrayList bean1() {
                      return new ArrayList();
                  }
              }
              """
          )
        );
    }

    @SuppressWarnings({"Convert2MethodRef", "CodeBlock2Expr"})
    @Test
    void nestedCase() {
        //language=java
        rewriteRun(
          java(
            """
              import org.springframework.context.annotation.Bean;
              import java.util.List;
              import java.util.ArrayList;
              import java.util.Stack;
              import java.util.concurrent.Callable;

              class A {
                  @Bean
                  List bean1() {
                      Callable<List> callable = () -> {
                          return new ArrayList();
                      };
                      return new Stack();
                  }
              }
              """,
            """
              import org.springframework.context.annotation.Bean;
              import java.util.List;
              import java.util.ArrayList;
              import java.util.Stack;
              import java.util.concurrent.Callable;

              class A {
                  @Bean
                  Stack bean1() {
                      Callable<List> callable = () -> {
                          return new ArrayList();
                      };
                      return new Stack();
                  }
              }
              """
          )
        );
    }

    @Test
    void sameTypeFromEveryReturn() {
        //language=java
        rewriteRun(
          java(
            """
              import org.springframework.context.annotation.Bean;
              import java.util.ArrayList;
              import java.util.List;

              class A {
                  @Bean
                  List bean1(boolean empty) {
                      if (empty) {
                          return new ArrayList();
                      }
                      return new ArrayList(10);
                  }
              }
              """,
            """
              import org.springframework.context.annotation.Bean;
              import java.util.ArrayList;

              class A {
                  @Bean
                  ArrayList bean1(boolean empty) {
                      if (empty) {
                          return new ArrayList();
                      }
                      return new ArrayList(10);
                  }
              }
              """
          )
        );
    }

    @Test
    void arrayType() {
        //language=java
        rewriteRun(
          java(
            """
              import org.springframework.context.annotation.Bean;
              import java.util.List;
              import java.util.ArrayList;

              class A {
                  @Bean
                  List[] bean1() {
                      return new ArrayList[0];
                  }
              }
              """,
            """
              import org.springframework.context.annotation.Bean;
              import java.util.ArrayList;

              class A {
                  @Bean
                  ArrayList[] bean1() {
                      return new ArrayList[0];
                  }
              }
              """,
            spec -> spec.afterRecipe(cu -> {
                var md = (J.MethodDeclaration) cu.getClasses().getFirst().getBody().getStatements().getFirst();
                var returnType = (J.ArrayType) md.getReturnTypeExpression();
                assertThat(returnType.getType()).hasToString("java.util.ArrayList[]");
                assertThat(returnType.getElementType().getType()).hasToString("java.util.ArrayList");
                assertThat(md.getMethodType().getReturnType()).isSameAs(returnType.getType());
            })
          )
        );
    }

    @Nested
    class NoChange {

        @Test
        void differentTypesFromReturns() {
            //language=java
            rewriteRun(
              java(
                """
                  import org.springframework.context.annotation.Bean;
                  import java.util.ArrayList;
                  import java.util.LinkedList;
                  import java.util.List;

                  class A {
                      @Bean
                      List bean1(boolean linked) {
                          if (linked) {
                              return new LinkedList();
                          }
                          return new ArrayList();
                      }
                  }
                  """
              )
            );
        }

        @Test
        void notApplicableCase() {
            //language=java
            rewriteRun(
              java(
                """
                  import org.springframework.context.annotation.Bean;
                  import java.util.ArrayList;

                  class A {
                      @Bean
                      ArrayList bean1() {
                          return new ArrayList();
                      }
                  }
                  """
              )
            );
        }

        @Test
        void notApplicablePrimitiveTypeCase() {
            //language=java
            rewriteRun(
              java(
                """
                  import org.springframework.context.annotation.Bean;

                  class A {
                      @Bean
                      String bean1() {
                          return "hello";
                      }
                  }
                  """
              )
            );
        }

        @Test
        void anonymousClassKeepsDeclaredType() {
            //language=java
            rewriteRun(
              java(
                """
                  import org.springframework.context.annotation.Bean;

                  class A {
                      @Bean
                      Runnable bean1() {
                          return new Runnable() {
                              @Override
                              public void run() {
                              }
                          };
                      }
                  }
                  """
              )
            );
        }

        @Test
        void conditionThatReadsTheReturnType() {
            //language=java
            rewriteRun(
              spec -> spec.parser(JavaParser.fromJavaVersion()
                .classpathFromResources(new InMemoryExecutionContext(), "spring-context-5.+", "spring-boot-autoconfigure-3.+")),
              java(
                """
                  import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
                  import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
                  import org.springframework.context.annotation.Bean;

                  import java.util.concurrent.Executor;
                  import java.util.concurrent.ForkJoinPool;

                  class A {
                      @Bean
                      @ConditionalOnMissingBean
                      Executor executor() {
                          return new ForkJoinPool();
                      }

                      @Bean
                      @ConditionalOnBean(annotation = Deprecated.class)
                      Executor second() {
                          return new ForkJoinPool();
                      }
                  }
                  """
              )
            );
        }

        @Test
        void conditionThatNamesItsBean() {
            //language=java
            rewriteRun(
              spec -> spec.parser(JavaParser.fromJavaVersion()
                .classpathFromResources(new InMemoryExecutionContext(), "spring-context-5.+", "spring-boot-autoconfigure-3.+")),
              java(
                """
                  import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
                  import org.springframework.context.annotation.Bean;

                  import java.util.concurrent.Executor;
                  import java.util.concurrent.ForkJoinPool;

                  class A {
                      @Bean
                      @ConditionalOnMissingBean(Executor.class)
                      Executor executor() {
                          return new ForkJoinPool();
                      }

                      @Bean
                      @ConditionalOnMissingBean(name = "other")
                      Executor second() {
                          return new ForkJoinPool();
                      }
                  }
                  """,
                """
                  import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
                  import org.springframework.context.annotation.Bean;

                  import java.util.concurrent.Executor;
                  import java.util.concurrent.ForkJoinPool;

                  class A {
                      @Bean
                      @ConditionalOnMissingBean(Executor.class)
                      ForkJoinPool executor() {
                          return new ForkJoinPool();
                      }

                      @Bean
                      @ConditionalOnMissingBean(name = "other")
                      ForkJoinPool second() {
                          return new ForkJoinPool();
                      }
                  }
                  """
              )
            );
        }

        @Test
        void localClassKeepsDeclaredType() {
            //language=java
            rewriteRun(
              java(
                """
                  import org.springframework.context.annotation.Bean;

                  class A {
                      @Bean
                      Runnable bean1() {
                          class Task implements Runnable {
                              @Override
                              public void run() {
                              }
                          }
                          return new Task();
                      }
                  }
                  """
              )
            );
        }
    }
}
