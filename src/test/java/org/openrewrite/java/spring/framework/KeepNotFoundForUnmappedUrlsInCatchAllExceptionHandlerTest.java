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
import org.openrewrite.java.marker.JavaSourceSet;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import java.util.List;
import java.util.Map;

import static org.openrewrite.Tree.randomId;
import static org.openrewrite.java.Assertions.java;

class KeepNotFoundForUnmappedUrlsInCatchAllExceptionHandlerTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new KeepNotFoundForUnmappedUrlsInCatchAllExceptionHandler())
          .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(),
            "spring-core-5",
            "spring-beans-5",
            "spring-context-5",
            "spring-web-5",
            "spring-webmvc-5"));
    }

    @DocumentExample
    @Test
    void catchAllException() {
        rewriteRun(
          java(
            """
              import org.springframework.http.ResponseEntity;
              import org.springframework.web.bind.annotation.ControllerAdvice;
              import org.springframework.web.bind.annotation.ExceptionHandler;

              @ControllerAdvice
              class ExceptionControllerAdvice {
                  @ExceptionHandler(Exception.class)
                  public ResponseEntity<String> exception(Exception e) {
                      return ResponseEntity.badRequest().body(e.getMessage());
                  }
              }
              """,
            """
              import org.springframework.http.ResponseEntity;
              import org.springframework.web.bind.annotation.ControllerAdvice;
              import org.springframework.web.bind.annotation.ExceptionHandler;
              import org.springframework.web.servlet.resource.NoResourceFoundException;

              @ControllerAdvice
              class ExceptionControllerAdvice {
                  @ExceptionHandler(Exception.class)
                  public ResponseEntity<String> exception(Exception e) {
                      return ResponseEntity.badRequest().body(e.getMessage());
                  }

                  @ExceptionHandler(NoResourceFoundException.class)
                  public void rethrowNoResourceFoundException(NoResourceFoundException ex) throws NoResourceFoundException {
                      // Spring MVC answers an unmapped URL with a 404, which the catch-all handler would replace
                      throw ex;
                  }
              }
              """
          )
        );
    }

    @Test
    void catchAllThrowableAmongOthersInRestControllerAdvice() {
        rewriteRun(
          java(
            """
              import org.springframework.http.HttpStatus;
              import org.springframework.web.bind.annotation.ExceptionHandler;
              import org.springframework.web.bind.annotation.ResponseStatus;
              import org.springframework.web.bind.annotation.RestControllerAdvice;

              @RestControllerAdvice
              class GlobalExceptionHandler {
                  @ExceptionHandler(value = {IllegalArgumentException.class, Throwable.class})
                  @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                  String handle(Throwable e) {
                      return e.getMessage();
                  }
              }
              """,
            """
              import org.springframework.http.HttpStatus;
              import org.springframework.web.bind.annotation.ExceptionHandler;
              import org.springframework.web.bind.annotation.ResponseStatus;
              import org.springframework.web.bind.annotation.RestControllerAdvice;
              import org.springframework.web.servlet.resource.NoResourceFoundException;

              @RestControllerAdvice
              class GlobalExceptionHandler {
                  @ExceptionHandler(value = {IllegalArgumentException.class, Throwable.class})
                  @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                  String handle(Throwable e) {
                      return e.getMessage();
                  }

                  @ExceptionHandler(NoResourceFoundException.class)
                  public void rethrowNoResourceFoundException(NoResourceFoundException ex) throws NoResourceFoundException {
                      // Spring MVC answers an unmapped URL with a 404, which the catch-all handler would replace
                      throw ex;
                  }
              }
              """
          )
        );
    }

    @Test
    void catchAllByParameterType() {
        rewriteRun(
          java(
            """
              import org.springframework.web.bind.annotation.ExceptionHandler;
              import org.springframework.web.bind.annotation.RestControllerAdvice;

              @RestControllerAdvice
              class GlobalExceptionHandler {
                  @ExceptionHandler
                  String handle(Exception e) {
                      return e.getMessage();
                  }
              }
              """,
            """
              import org.springframework.web.bind.annotation.ExceptionHandler;
              import org.springframework.web.bind.annotation.RestControllerAdvice;
              import org.springframework.web.servlet.resource.NoResourceFoundException;

              @RestControllerAdvice
              class GlobalExceptionHandler {
                  @ExceptionHandler
                  String handle(Exception e) {
                      return e.getMessage();
                  }

                  @ExceptionHandler(NoResourceFoundException.class)
                  public void rethrowNoResourceFoundException(NoResourceFoundException ex) throws NoResourceFoundException {
                      // Spring MVC answers an unmapped URL with a 404, which the catch-all handler would replace
                      throw ex;
                  }
              }
              """
          )
        );
    }

    @Nested
    class NoChange {

        @Test
        void specificExceptionsOnly() {
            rewriteRun(
              java(
                """
                  import org.springframework.web.bind.annotation.ExceptionHandler;
                  import org.springframework.web.bind.annotation.RestControllerAdvice;

                  @RestControllerAdvice
                  class GlobalExceptionHandler {
                      @ExceptionHandler(IllegalStateException.class)
                      String handle(IllegalStateException e) {
                          return e.getMessage();
                      }

                      @ExceptionHandler
                      String handle(RuntimeException e) {
                          return e.getMessage();
                      }
                  }
                  """
              )
            );
        }

        @Test
        void extendsResponseEntityExceptionHandler() {
            rewriteRun(
              java(
                """
                  import org.springframework.web.bind.annotation.ControllerAdvice;
                  import org.springframework.web.bind.annotation.ExceptionHandler;
                  import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

                  @ControllerAdvice
                  class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
                      @ExceptionHandler(Exception.class)
                      String handle(Exception e) {
                          return e.getMessage();
                      }
                  }
                  """
              )
            );
        }

        @Test
        void controllerLocalHandler() {
            rewriteRun(
              java(
                """
                  import org.springframework.stereotype.Controller;
                  import org.springframework.web.bind.annotation.ExceptionHandler;

                  @Controller
                  class OwnerController {
                      @ExceptionHandler(Exception.class)
                      String handle(Exception e) {
                          return "error";
                      }
                  }
                  """
              )
            );
        }

        @Test
        void webFlux() {
            rewriteRun(
              java(
                """
                  import org.springframework.web.bind.annotation.ExceptionHandler;
                  import org.springframework.web.bind.annotation.RestControllerAdvice;

                  @RestControllerAdvice
                  class GlobalExceptionHandler {
                      @ExceptionHandler(Exception.class)
                      String handle(Exception e) {
                          return e.getMessage();
                      }
                  }
                  """,
                spec -> spec.markers(new JavaSourceSet(randomId(), "main",
                  List.of(JavaType.ShallowClass.build("org.springframework.web.reactive.DispatcherHandler")), Map.of()))
              )
            );
        }
    }
}
