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
package org.openrewrite.java.spring.framework;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.java;

class RemoveWebRequestFromInitBinderTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec
          .recipe(new RemoveWebRequestFromInitBinder())
          .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(),
            "spring-beans-4",
            "spring-context-4",
            "spring-core-4",
            "spring-web-4",
            "javax.servlet-api-4"));
    }

    @DocumentExample
    @Test
    void implementation() {
        rewriteRun(
          //language=java
          java(
            """
              import org.springframework.beans.propertyeditors.StringTrimmerEditor;
              import org.springframework.web.bind.WebDataBinder;
              import org.springframework.web.bind.support.WebBindingInitializer;
              import org.springframework.web.context.request.WebRequest;

              class BindingInitializer implements WebBindingInitializer {
                  @Override
                  public void initBinder(WebDataBinder binder, WebRequest request) {
                      binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
                  }
              }
              """,
            """
              import org.springframework.beans.propertyeditors.StringTrimmerEditor;
              import org.springframework.web.bind.WebDataBinder;
              import org.springframework.web.bind.support.WebBindingInitializer;

              class BindingInitializer implements WebBindingInitializer {
                  @Override
                  public void initBinder(WebDataBinder binder) {
                      binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
                  }
              }
              """
          )
        );
    }

    @Test
    void subclassCallingSuper() {
        rewriteRun(
          //language=java
          java(
            """
              import org.springframework.web.bind.WebDataBinder;
              import org.springframework.web.bind.support.ConfigurableWebBindingInitializer;
              import org.springframework.web.context.request.WebRequest;

              class BindingInitializer extends ConfigurableWebBindingInitializer {
                  @Override
                  public void initBinder(WebDataBinder binder, WebRequest request) {
                      super.initBinder(binder, request);
                      binder.setAutoGrowCollectionLimit(1000);
                  }
              }
              """,
            """
              import org.springframework.web.bind.WebDataBinder;
              import org.springframework.web.bind.support.ConfigurableWebBindingInitializer;

              class BindingInitializer extends ConfigurableWebBindingInitializer {
                  @Override
                  public void initBinder(WebDataBinder binder) {
                      super.initBinder(binder);
                      binder.setAutoGrowCollectionLimit(1000);
                  }
              }
              """
          )
        );
    }

    @Test
    void call() {
        rewriteRun(
          //language=java
          java(
            """
              import javax.servlet.http.HttpServletRequest;
              import org.springframework.web.bind.ServletRequestDataBinder;
              import org.springframework.web.bind.support.WebBindingInitializer;
              import org.springframework.web.context.request.ServletWebRequest;

              class BaseCommandController {
                  private WebBindingInitializer webBindingInitializer;

                  protected void initBinder(HttpServletRequest request, ServletRequestDataBinder binder) {
                      if (this.webBindingInitializer != null) {
                          this.webBindingInitializer.initBinder(binder, new ServletWebRequest(request));
                      }
                  }
              }
              """,
            """
              import javax.servlet.http.HttpServletRequest;
              import org.springframework.web.bind.ServletRequestDataBinder;
              import org.springframework.web.bind.support.WebBindingInitializer;

              class BaseCommandController {
                  private WebBindingInitializer webBindingInitializer;

                  protected void initBinder(HttpServletRequest request, ServletRequestDataBinder binder) {
                      if (this.webBindingInitializer != null) {
                          this.webBindingInitializer.initBinder(binder);
                      }
                  }
              }
              """
          )
        );
    }

    @Nested
    class NoChange {

        @Test
        void implementationUsingRequest() {
            rewriteRun(
              //language=java
              java(
                """
                  import org.springframework.web.bind.WebDataBinder;
                  import org.springframework.web.bind.support.WebBindingInitializer;
                  import org.springframework.web.context.request.WebRequest;

                  class BindingInitializer implements WebBindingInitializer {
                      @Override
                      public void initBinder(WebDataBinder binder, WebRequest request) {
                          if (request.isUserInRole("admin")) {
                              binder.setAllowedFields("*");
                          }
                      }
                  }
                  """
              )
            );
        }

        @Test
        void controllerMethod() {
            rewriteRun(
              //language=java
              java(
                """
                  import org.springframework.web.bind.WebDataBinder;
                  import org.springframework.web.bind.annotation.InitBinder;
                  import org.springframework.web.context.request.WebRequest;

                  class OwnerController {
                      @InitBinder
                      public void initBinder(WebDataBinder binder, WebRequest request) {
                          binder.setDisallowedFields("id");
                      }
                  }
                  """
              )
            );
        }

        @Test
        void alreadyHasReplacement() {
            rewriteRun(
              spec -> spec.parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(),
                "spring-beans-5",
                "spring-context-5",
                "spring-core-5",
                "spring-web-5.3")),
              //language=java
              java(
                """
                  import org.springframework.web.bind.WebDataBinder;
                  import org.springframework.web.bind.support.WebBindingInitializer;
                  import org.springframework.web.context.request.WebRequest;

                  class BindingInitializer implements WebBindingInitializer {
                      @Override
                      public void initBinder(WebDataBinder binder) {
                          binder.setDisallowedFields("id");
                      }

                      @Override
                      public void initBinder(WebDataBinder binder, WebRequest request) {
                          binder.setDisallowedFields("id", "version");
                      }
                  }
                  """
              )
            );
        }
    }
}
