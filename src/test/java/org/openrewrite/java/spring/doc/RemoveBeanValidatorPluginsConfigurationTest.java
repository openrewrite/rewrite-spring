/*
 * Copyright 2025 the original author or authors.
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
package org.openrewrite.java.spring.doc;

import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.java;

class RemoveBeanValidatorPluginsConfigurationTest implements RewriteTest {


    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new RemoveBeanValidatorPluginsConfiguration())
          .parser(JavaParser.fromJavaVersion()
            .classpathFromResources(new InMemoryExecutionContext(), "spring-context-5.+", "springfox-bean-validators-3.+"));
    }

    @DocumentExample
    @Test
    void removeImportWithBeanValidatorPluginsConfiguration() {
        rewriteRun(
          //language=java
          java(
            """
              import org.springframework.context.annotation.Configuration;
              import org.springframework.context.annotation.Import;
              import springfox.bean.validators.configuration.BeanValidatorPluginsConfiguration;

              @Configuration
              @Import(BeanValidatorPluginsConfiguration.class)
              class ApplicationConfiguration {}
              """,
            """
              import org.springframework.context.annotation.Configuration;

              @Configuration
              class ApplicationConfiguration {}
              """
          )
        );
    }

    @Test
    void removeImportWithBeanValidatorPluginsConfigurationWhenSingleArray() {
        rewriteRun(
          //language=java
          java(
            """
              import org.springframework.context.annotation.Configuration;
              import org.springframework.context.annotation.Import;
              import springfox.bean.validators.configuration.BeanValidatorPluginsConfiguration;

              @Configuration
              @Import({BeanValidatorPluginsConfiguration.class})
              class ApplicationConfiguration {}
              """,
            """
              import org.springframework.context.annotation.Configuration;

              @Configuration
              class ApplicationConfiguration {}
              """
          )
        );
    }

    @Test
    void removeBeanValidatorPluginsConfigurationWhenMultipleArray() {
        //language=java
        rewriteRun(
          java(
            """
              class Some {}
              class SomeOther {}
              """
          ),
          java(
            """
              import org.springframework.context.annotation.Configuration;
              import org.springframework.context.annotation.Import;
              import springfox.bean.validators.configuration.BeanValidatorPluginsConfiguration;

              @Configuration
              @Import({Some.class, BeanValidatorPluginsConfiguration.class, SomeOther.class})
              class ApplicationConfiguration {}
              """,
            """
              import org.springframework.context.annotation.Configuration;
              import org.springframework.context.annotation.Import;

              @Configuration
              @Import({Some.class, SomeOther.class})
              class ApplicationConfiguration {}
              """
          )
        );
    }

    @Test
    void keepImportOfNestedClass() {
        rewriteRun(
          //language=java
          java(
            """
              import org.springframework.context.annotation.Import;
              import springfox.bean.validators.configuration.BeanValidatorPluginsConfiguration;

              @Import(BeanValidatorPluginsConfiguration.class)
              class ApplicationConfiguration {

                  @Import(Other.class)
                  static class Nested {
                  }

                  static class Other {
                  }
              }
              """,
            """
              import org.springframework.context.annotation.Import;

              class ApplicationConfiguration {

                  @Import(Other.class)
                  static class Nested {
                  }

                  static class Other {
                  }
              }
              """
          )
        );
    }
}
