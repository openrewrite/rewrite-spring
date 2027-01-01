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
package org.openrewrite.java.spring.framework;

import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.Issue;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.TypeUtils;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.openrewrite.java.Assertions.java;

class MigrateResponseStatusExceptionTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipeFromResources("org.openrewrite.java.spring.framework.MigrateResponseStatusException")
          //language=java
          .parser(JavaParser.fromJavaVersion().dependsOn(
              """
                package org.springframework.web.server;

                import org.springframework.http.HttpStatus;

                public class ResponseStatusException extends RuntimeException {
                	private int status;
                	public HttpStatus getStatus() {
                		return HttpStatus.valueOf(this.status);
                	}
                	public int getRawStatusCode() {
                		return this.status;
                	}
                }
                """,
              """
                package org.springframework.http;
                public enum HttpStatus { OK }
                """,
              """
                package org.springframework.web.client;

                public class RestClientResponseException extends RuntimeException {
                    private int rawStatusCode;
                    public int getRawStatusCode() {
                        return this.rawStatusCode;
                    }
                }
                """,
              """
                package org.springframework.web.client;

                public class HttpServerErrorException extends HttpStatusCodeException {
                }
                """,
              """
                package org.springframework.web.client;

                public class HttpStatusCodeException extends RestClientResponseException {
                }
                """,
              """
                package org.springframework.web.client;

                public class HttpClientErrorException extends HttpStatusCodeException {
                }
                """
            )
          );
    }

    @DocumentExample
    @Issue("https://github.com/openrewrite/rewrite-spring/issues/554")
    @Test
    void migrateResponseStatusExceptionGetStatusMethod() {
        rewriteRun(
          //language=java
          java(
            """
              import org.springframework.http.HttpStatus;
              import org.springframework.web.server.ResponseStatusException;

              class A {
                  void foo(ResponseStatusException e) {
                      HttpStatus i = e.getStatus();
                  }
              }
              """,
            """
              import org.springframework.http.HttpStatusCode;
              import org.springframework.web.server.ResponseStatusException;

              class A {
                  void foo(ResponseStatusException e) {
                      HttpStatusCode i = e.getStatusCode();
                  }
              }
              """
          )
        );
    }

    @Test
    void keepLineBreakAndCommentBeforeGetStatus() {
        rewriteRun(
          //language=java
          java(
            """
              import org.springframework.http.HttpStatus;
              import org.springframework.web.server.ResponseStatusException;

              class A {
                  void foo(ResponseStatusException e) {
                      HttpStatus i = e
                          // the status of the response
                          .getStatus();
                  }
              }
              """,
            """
              import org.springframework.http.HttpStatusCode;
              import org.springframework.web.server.ResponseStatusException;

              class A {
                  void foo(ResponseStatusException e) {
                      HttpStatusCode i = e
                          // the status of the response
                          .getStatusCode();
                  }
              }
              """,
            spec -> spec.afterRecipe(cu -> new JavaIsoVisitor<Integer>() {
                @Override
                public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, Integer p) {
                    if ("getStatusCode".equals(method.getSimpleName())) {
                        assertThat(TypeUtils.isOfClassType(method.getMethodType().getReturnType(), "org.springframework.http.HttpStatusCode")).isTrue();
                    }
                    return super.visitMethodInvocation(method, p);
                }
            }.visit(cu, 0))
          )
        );
    }

    @Issue("https://github.com/openrewrite/rewrite-spring/issues/554")
    @Test
    void migrateResponseStatusExceptionGetRawStatusCodeMethod() {
        rewriteRun(
          //language=java
          java(
            """
              import org.springframework.web.server.ResponseStatusException;
              class A {
                  void foo(ResponseStatusException e) {
                      int i = e.getRawStatusCode();
                  }
              }
              """,
            """
              import org.springframework.web.server.ResponseStatusException;
              class A {
                  void foo(ResponseStatusException e) {
                      int i = e.getStatusCode().value();
                  }
              }
              """
          )
        );
    }

    @Issue("https://github.com/moderneinc/customer-requests/issues/1955")
    @Test
    void migrateRestClientResponseExceptionGetRawStatusCodeMethod() {
        rewriteRun(
          //language=java
          java(
            """
              import org.springframework.web.client.RestClientResponseException;
              class A {
                  void foo(RestClientResponseException e) {
                      int i = e.getRawStatusCode();
                  }
              }
              """,
            """
              import org.springframework.web.client.RestClientResponseException;
              class A {
                  void foo(RestClientResponseException e) {
                      int i = e.getStatusCode().value();
                  }
              }
              """
          )
        );
    }

    @Issue("https://github.com/moderneinc/customer-requests/issues/1955")
    @Test
    void migrateHttpServerErrorExceptionGetRawStatusCodeMethod() {
        rewriteRun(
          //language=java
          java(
            """
              import org.springframework.web.client.HttpServerErrorException;
              class A {
                  void foo(HttpServerErrorException e) {
                      int i = e.getRawStatusCode();
                  }
              }
              """,
            """
              import org.springframework.web.client.HttpServerErrorException;
              class A {
                  void foo(HttpServerErrorException e) {
                      int i = e.getStatusCode().value();
                  }
              }
              """
          )
        );
    }

    @Issue("https://github.com/moderneinc/customer-requests/issues/1955")
    @Test
    void migrateHttpClientErrorExceptionGetRawStatusCodeMethod() {
        rewriteRun(
          //language=java
          java(
            """
              import org.springframework.web.client.HttpClientErrorException;
              class A {
                  void foo(HttpClientErrorException e) {
                      int i = e.getRawStatusCode();
                  }
              }
              """,
            """
              import org.springframework.web.client.HttpClientErrorException;
              class A {
                  void foo(HttpClientErrorException e) {
                      int i = e.getStatusCode().value();
                  }
              }
              """
          )
        );
    }

    @Test
    void keepOtherHttpStatusVariables() {
        rewriteRun(
          //language=java
          java(
            """
              import org.springframework.http.HttpStatus;
              import org.springframework.web.server.ResponseStatusException;

              class A {
                  private HttpStatus fallback = HttpStatus.OK;

                  String name(HttpStatus status) {
                      return status.name() + fallback.name();
                  }

                  Object foo(ResponseStatusException e, boolean ok) {
                      final HttpStatus initialized = ok ? HttpStatus.OK : e.getStatus();
                      HttpStatus assigned;
                      assigned = e.getStatus();
                      return ok ? initialized : assigned;
                  }
              }
              """,
            """
              import org.springframework.http.HttpStatus;
              import org.springframework.http.HttpStatusCode;
              import org.springframework.web.server.ResponseStatusException;

              class A {
                  private HttpStatus fallback = HttpStatus.OK;

                  String name(HttpStatus status) {
                      return status.name() + fallback.name();
                  }

                  Object foo(ResponseStatusException e, boolean ok) {
                      final HttpStatusCode initialized = ok ? HttpStatus.OK : e.getStatusCode();
                      HttpStatusCode assigned;
                      assigned = e.getStatusCode();
                      return ok ? initialized : assigned;
                  }
              }
              """
          )
        );
    }
}
