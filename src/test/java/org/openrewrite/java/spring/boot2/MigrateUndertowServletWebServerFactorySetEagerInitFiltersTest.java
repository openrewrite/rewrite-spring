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

class MigrateUndertowServletWebServerFactorySetEagerInitFiltersTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipeFromResources("org.openrewrite.java.spring.boot2.MigrateUndertowServletWebServerFactorySetEagerInitFilters")
          .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(), "spring-boot-2.4",
            "spring-beans-5", "spring-context-5", "spring-core-5", "spring-web-5", "javax.servlet-api-4"));
    }

    @DocumentExample
    @Test
    void setEagerInitFilters() {
        rewriteRun(
          //language=java
          java(
            """
              import org.springframework.boot.web.embedded.undertow.UndertowServletWebServerFactory;

              class Test {
                  void configure(UndertowServletWebServerFactory factory, boolean eager) {
                      factory.setEagerInitFilters(eager);
                  }
              }
              """,
            """
              import org.springframework.boot.web.embedded.undertow.UndertowServletWebServerFactory;

              class Test {
                  void configure(UndertowServletWebServerFactory factory, boolean eager) {
                      factory.setEagerFilterInit(eager);
                  }
              }
              """
          )
        );
    }
}
