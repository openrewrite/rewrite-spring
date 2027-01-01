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
import org.openrewrite.test.SourceSpecs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.openrewrite.java.Assertions.*;
import static org.openrewrite.xml.Assertions.xml;

class CopyRemovedMultiActionControllerTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec
          .recipe(new CopyRemovedMultiActionController())
          .parser(JavaParser.fromJavaVersion()
            .classpathFromResources(new InMemoryExecutionContext(),
              "javax.servlet-api-4",
              "spring-beans-5",
              "spring-context-5",
              "spring-core-5",
              "spring-web-5.3",
              "spring-webmvc-5.3")
            //language=java
            .dependsOn(
              """
                package org.springframework.web.servlet.mvc.multiaction;

                import javax.servlet.http.HttpServletRequest;

                public interface MethodNameResolver {
                    String getHandlerMethodName(HttpServletRequest request) throws NoSuchRequestHandlingMethodException;
                }
                """,
              """
                package org.springframework.web.servlet.mvc.multiaction;

                import javax.servlet.ServletException;

                public class NoSuchRequestHandlingMethodException extends ServletException {
                }
                """,
              """
                package org.springframework.web.servlet.mvc.multiaction;

                import org.springframework.web.servlet.mvc.AbstractController;

                public abstract class MultiActionController extends AbstractController {
                }
                """
            ));
    }

    @DocumentExample
    @Test
    void usedInJava() {
        rewriteRun(
          mavenProject("app",
            srcMainJava(
              //language=java
              java(
                """
                  package com.example;

                  import org.springframework.web.servlet.mvc.multiaction.MethodNameResolver;

                  class FormController {
                      private MethodNameResolver methodNameResolver;
                  }
                  """
              ),
              copied("MethodNameResolver", "public interface MethodNameResolver {"),
              copied("NoSuchRequestHandlingMethodException", "public class NoSuchRequestHandlingMethodException extends ServletException {")
            )
          )
        );
    }

    @Test
    void usedInSpringXml() {
        rewriteRun(
          mavenProject("app",
            srcMainJava(
              //language=java
              java(
                """
                  package com.example;

                  class Application {
                  }
                  """
              ),
              copied("AbstractUrlMethodNameResolver", "public abstract class AbstractUrlMethodNameResolver implements MethodNameResolver {"),
              copied("MethodNameResolver", "public interface MethodNameResolver {"),
              copied("NoSuchRequestHandlingMethodException", "public class NoSuchRequestHandlingMethodException extends ServletException {"),
              copied("PropertiesMethodNameResolver", "public class PropertiesMethodNameResolver extends AbstractUrlMethodNameResolver")
            ),
            //language=xml
            xml(
              """
                <?xml version="1.0" encoding="UTF-8"?>
                <beans xmlns="http://www.springframework.org/schema/beans">
                    <bean id="methodNameResolver" class="org.springframework.web.servlet.mvc.multiaction.PropertiesMethodNameResolver">
                        <property name="mappings">
                            <props>
                                <prop key="/orders.htm">list</prop>
                            </props>
                        </property>
                    </bean>
                </beans>
                """,
              spec -> spec.path("src/main/webapp/WEB-INF/app-servlet.xml")
            )
          )
        );
    }

    @Test
    void controller() {
        rewriteRun(
          mavenProject("app",
            srcMainJava(
              //language=java
              java(
                """
                  import org.springframework.web.servlet.mvc.multiaction.MultiActionController;

                  class OrderController extends MultiActionController {
                  }
                  """
              ),
              copied("AbstractUrlMethodNameResolver", "public abstract class AbstractUrlMethodNameResolver implements MethodNameResolver {"),
              copied("InternalPathMethodNameResolver", "public class InternalPathMethodNameResolver extends AbstractUrlMethodNameResolver {"),
              copied("MethodNameResolver", "public interface MethodNameResolver {"),
              copied("MultiActionController", "public class MultiActionController extends AbstractController implements LastModified {"),
              copied("NoSuchRequestHandlingMethodException", "public class NoSuchRequestHandlingMethodException extends ServletException {")
            )
          )
        );
    }

    private static SourceSpecs copied(String className, String declaration) {
        //noinspection LanguageMismatch
        return java(null, spec -> spec
          .path("org/springframework/web/servlet/mvc/multiaction/" + className + ".java")
          .after(actual -> assertThat(actual)
                    .contains("Licensed under the Apache License, Version 2.0", "Copied from Spring Framework 4.3.30", declaration).actual()));
    }

    @Nested
    class NoChange {

        @Test
        void alreadyCopied() {
            rewriteRun(
              spec -> spec.parser(JavaParser.fromJavaVersion()
                .classpathFromResources(new InMemoryExecutionContext(), "javax.servlet-api-4")),
              mavenProject("app",
                srcMainJava(
                  //language=java
                  java(
                    """
                      package org.springframework.web.servlet.mvc.multiaction;

                      import javax.servlet.http.HttpServletRequest;

                      public interface MethodNameResolver {
                          String getHandlerMethodName(HttpServletRequest request);
                      }
                      """
                  ),
                  //language=java
                  java(
                    """
                      package com.example;

                      import org.springframework.web.servlet.mvc.multiaction.MethodNameResolver;

                      class FormController {
                          private MethodNameResolver methodNameResolver;
                      }
                      """
                  )
                )
              )
            );
        }

        @Test
        void notUsed() {
            rewriteRun(
              mavenProject("app",
                srcMainJava(
                  //language=java
                  java(
                    """
                      import org.springframework.web.servlet.mvc.AbstractController;

                      abstract class OrderController extends AbstractController {
                      }
                      """
                  )
                )
              )
            );
        }
    }
}
