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

class MigrateRequestMappingInfoPatternsConditionTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new MigrateRequestMappingInfoPatternsCondition())
          .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(),
            "spring-core-5",
            "spring-beans-5",
            "spring-context-5",
            "spring-web-5",
            "spring-webmvc-5"));
    }

    @DocumentExample
    @Test
    void nullCheckedPatterns() {
        rewriteRun(
          java(
            """
              import java.util.HashSet;
              import java.util.Map;
              import java.util.Set;
              import org.springframework.web.method.HandlerMethod;
              import org.springframework.web.servlet.mvc.method.RequestMappingInfo;

              class AnonymousUrls {
                  Set<String> find(Map<RequestMappingInfo, HandlerMethod> handlerMethods) {
                      Set<String> urls = new HashSet<>();
                      for (Map.Entry<RequestMappingInfo, HandlerMethod> entry : handlerMethods.entrySet()) {
                          if (entry.getKey().getPatternsCondition() != null) {
                              urls.addAll(entry.getKey().getPatternsCondition().getPatterns());
                          }
                      }
                      return urls;
                  }
              }
              """,
            """
              import java.util.HashSet;
              import java.util.Map;
              import java.util.Set;
              import org.springframework.web.method.HandlerMethod;
              import org.springframework.web.servlet.mvc.method.RequestMappingInfo;

              class AnonymousUrls {
                  Set<String> find(Map<RequestMappingInfo, HandlerMethod> handlerMethods) {
                      Set<String> urls = new HashSet<>();
                      for (Map.Entry<RequestMappingInfo, HandlerMethod> entry : handlerMethods.entrySet()) {
                          if (entry.getKey().getActivePatternsCondition() != null) {
                              urls.addAll(entry.getKey().getPatternValues());
                          }
                      }
                      return urls;
                  }
              }
              """
          )
        );
    }

    @Test
    void patterns() {
        rewriteRun(
          java(
            """
              import java.util.Set;
              import org.springframework.web.servlet.mvc.method.RequestMappingInfo;

              class Endpoint {
                  Set<String> patterns(RequestMappingInfo info) {
                      return info.getPatternsCondition().getPatterns();
                  }

                  String first(RequestMappingInfo info) {
                      return info.getPatternsCondition()
                              .getPatterns().iterator().next();
                  }
              }
              """,
            """
              import java.util.Set;
              import org.springframework.web.servlet.mvc.method.RequestMappingInfo;

              class Endpoint {
                  Set<String> patterns(RequestMappingInfo info) {
                      return info.getPatternValues();
                  }

                  String first(RequestMappingInfo info) {
                      return info.getPatternValues().iterator().next();
                  }
              }
              """
          )
        );
    }

    @Test
    void nullCheckKeptWhileConditionIsStillRead() {
        rewriteRun(
          java(
            """
              import java.util.Set;
              import org.springframework.web.servlet.mvc.condition.PatternsRequestCondition;
              import org.springframework.web.servlet.mvc.method.RequestMappingInfo;

              class Endpoint {
                  Set<String> patterns(RequestMappingInfo info, PatternsRequestCondition other) {
                      if (info.getPatternsCondition() == null) {
                          return null;
                      }
                      info.getPatternsCondition().combine(other);
                      return info.getPatternsCondition().getPatterns();
                  }
              }
              """,
            """
              import java.util.Set;
              import org.springframework.web.servlet.mvc.condition.PatternsRequestCondition;
              import org.springframework.web.servlet.mvc.method.RequestMappingInfo;

              class Endpoint {
                  Set<String> patterns(RequestMappingInfo info, PatternsRequestCondition other) {
                      if (info.getPatternsCondition() == null) {
                          return null;
                      }
                      info.getPatternsCondition().combine(other);
                      return info.getPatternValues();
                  }
              }
              """
          )
        );
    }

    @Nested
    class NoChange {

        @Test
        void conditionAssignedToVariable() {
            rewriteRun(
              java(
                """
                  import java.util.Set;
                  import org.springframework.web.servlet.mvc.condition.PatternsRequestCondition;
                  import org.springframework.web.servlet.mvc.method.RequestMappingInfo;

                  class Endpoint {
                      Set<String> patterns(RequestMappingInfo info) {
                          PatternsRequestCondition condition = info.getPatternsCondition();
                          if (condition != null) {
                              return condition.getPatterns();
                          }
                          return info.getPathPatternsCondition().getPatternValues();
                      }
                  }
                  """
              )
            );
        }

        @Test
        void onlyNullCheck() {
            rewriteRun(
              java(
                """
                  import org.springframework.web.servlet.mvc.method.RequestMappingInfo;

                  class Endpoint {
                      boolean usesPathMatcher(RequestMappingInfo info) {
                          return info.getPatternsCondition() != null;
                      }
                  }
                  """
              )
            );
        }
    }
}
