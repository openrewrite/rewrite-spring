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

import org.junit.jupiter.api.Test;
import org.junitpioneer.jupiter.SetSystemProperty;
import org.openrewrite.DocumentExample;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.openrewrite.gradle.Assertions.buildGradle;
import static org.openrewrite.gradle.toolingapi.Assertions.withToolingApi;
import static org.openrewrite.java.Assertions.*;
import static org.openrewrite.maven.Assertions.pomXml;
import static org.openrewrite.xml.Assertions.xml;

class UpgradeSpringFramework_6_0Test implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipeFromResources("org.openrewrite.java.spring.framework.UpgradeSpringFramework_6_0")
          .beforeRecipe(withToolingApi());
    }

    @DocumentExample
    @Test
    void switchesHibernateToJakartaArtifacts() {
        rewriteRun(
          //language=xml
          pomXml(
            """
              <project>
                  <modelVersion>4.0.0</modelVersion>
                  <groupId>com.example</groupId>
                  <artifactId>app</artifactId>
                  <version>1.0.0</version>
                  <properties>
                      <maven.compiler.release>17</maven.compiler.release>
                  </properties>
                  <dependencies>
                      <dependency>
                          <groupId>org.hibernate</groupId>
                          <artifactId>hibernate-core</artifactId>
                          <version>5.4.33.Final</version>
                      </dependency>
                  </dependencies>
              </project>
              """,
            """
              <project>
                  <modelVersion>4.0.0</modelVersion>
                  <groupId>com.example</groupId>
                  <artifactId>app</artifactId>
                  <version>1.0.0</version>
                  <properties>
                      <maven.compiler.release>17</maven.compiler.release>
                  </properties>
                  <dependencies>
                      <dependency>
                          <groupId>org.hibernate</groupId>
                          <artifactId>hibernate-core-jakarta</artifactId>
                          <version>5.6.15.Final</version>
                      </dependency>
                  </dependencies>
              </project>
              """
          )
        );
    }

    @Test
    void upgradesSpringKafka() {
        rewriteRun(
          //language=xml
          pomXml(
            """
              <project>
                  <modelVersion>4.0.0</modelVersion>
                  <groupId>com.example</groupId>
                  <artifactId>app</artifactId>
                  <version>1.0.0</version>
                  <dependencies>
                      <dependency>
                          <groupId>org.springframework.kafka</groupId>
                          <artifactId>spring-kafka</artifactId>
                          <version>2.9.11</version>
                      </dependency>
                  </dependencies>
              </project>
              """,
            spec -> spec.after(actual ->
              assertThat(actual).containsPattern("<version>3\\.0\\.\\d+</version>").actual())
          )
        );
    }

    @Test
    void upgradesSpringIntegration() {
        rewriteRun(
          //language=xml
          pomXml(
            """
              <project>
                  <modelVersion>4.0.0</modelVersion>
                  <groupId>com.example</groupId>
                  <artifactId>app</artifactId>
                  <version>1.0.0</version>
                  <dependencies>
                      <dependency>
                          <groupId>org.springframework.integration</groupId>
                          <artifactId>spring-integration-core</artifactId>
                          <version>5.5.20</version>
                      </dependency>
                  </dependencies>
              </project>
              """,
            spec -> spec.after(actual ->
              assertThat(actual).containsPattern("<version>6\\.0\\.\\d+</version>").actual())
          )
        );
    }

    // Spring Boot 2 and dependency management 1.0 plugins use the `Upload` task, which Gradle 9 removed
    @SetSystemProperty(key = "org.openrewrite.test.gradleVersion", value = "8.14.5")
    @Test
    void upgradesDependencyManagementPluginInGradle() {
        rewriteRun(
          //language=groovy
          buildGradle(
            """
              plugins {
                  id 'java'
                  id 'io.spring.dependency-management' version '1.0.6.RELEASE'
              }
              """,
            spec -> spec.after(actual ->
              assertThat(actual).containsPattern("'1\\.1\\.\\d+'").actual())
          )
        );
    }

    @Test
    void upgradesToJava17() {
        rewriteRun(
          //language=groovy
          buildGradle(
            """
              plugins {
                  id 'java'
              }
              repositories {
                  mavenCentral()
              }
              java {
                  sourceCompatibility = JavaVersion.VERSION_1_8
                  targetCompatibility = JavaVersion.VERSION_1_8
              }
              dependencies {
                  implementation 'org.springframework:spring-context:5.3.39'
              }
              """,
            spec -> spec.after(gradle -> assertThat(gradle)
              .contains(
                "sourceCompatibility = JavaVersion.VERSION_17",
                "targetCompatibility = JavaVersion.VERSION_17")
              .containsPattern("org.springframework:spring-context:6\\.0\\.\\d+")
              .actual())
          )
        );
    }

    @Test
    void replacesRemovedSpringMvcClasses() {
        rewriteRun(
          spec -> spec.parser(JavaParser.fromJavaVersion()
            .classpathFromResources(new InMemoryExecutionContext(),
              "javax.servlet-api-4", "spring-beans-4", "spring-context-4", "spring-core-4", "spring-web-4")
            //language=java
            .dependsOn(
              """
                package org.springframework.web.servlet.mvc.multiaction;

                import javax.servlet.http.HttpServletRequest;

                public interface MethodNameResolver {
                    String getHandlerMethodName(HttpServletRequest request);
                }
                """
            )),
          mavenProject("app",
            srcMainJava(
              //language=java
              java(
                """
                  package com.example;

                  import org.springframework.web.bind.ServletRequestDataBinder;
                  import org.springframework.web.bind.support.WebBindingInitializer;
                  import org.springframework.web.context.request.ServletWebRequest;
                  import org.springframework.web.servlet.mvc.multiaction.MethodNameResolver;

                  import javax.servlet.http.HttpServletRequest;

                  abstract class FormController {
                      private MethodNameResolver methodNameResolver;
                      private WebBindingInitializer webBindingInitializer;

                      String methodName(HttpServletRequest request, ServletRequestDataBinder binder) throws Exception {
                          webBindingInitializer.initBinder(binder, new ServletWebRequest(request));
                          return methodNameResolver.getHandlerMethodName(request);
                      }
                  }
                  """,
                """
                  package com.example;

                  import org.springframework.web.bind.ServletRequestDataBinder;
                  import org.springframework.web.bind.support.WebBindingInitializer;
                  import org.springframework.web.servlet.mvc.multiaction.MethodNameResolver;

                  import jakarta.servlet.http.HttpServletRequest;

                  abstract class FormController {
                      private MethodNameResolver methodNameResolver;
                      private WebBindingInitializer webBindingInitializer;

                      String methodName(HttpServletRequest request, ServletRequestDataBinder binder) throws Exception {
                          webBindingInitializer.initBinder(binder);
                          return methodNameResolver.getHandlerMethodName(request);
                      }
                  }
                  """
              ),
              java(null, spec -> spec
                .path("org/springframework/web/servlet/mvc/multiaction/MethodNameResolver.java")
                .after(actual -> {
                    assertThat(actual).contains("import jakarta.servlet.http.HttpServletRequest;");
                    return actual;
                })),
              java(null, spec -> spec
                .path("org/springframework/web/servlet/mvc/multiaction/NoSuchRequestHandlingMethodException.java")
                .after(actual -> {
                    assertThat(actual).contains("import jakarta.servlet.ServletException;");
                    return actual;
                }))
            ),
            //language=xml
            xml(
              """
                <?xml version="1.0" encoding="UTF-8"?>
                <beans xmlns="http://www.springframework.org/schema/beans">
                    <bean id="multipartResolver" class="org.springframework.web.multipart.commons.CommonsMultipartResolver">
                        <property name="maxUploadSize" value="10485760"/>
                    </bean>
                </beans>
                """,
              """
                <?xml version="1.0" encoding="UTF-8"?>
                <beans xmlns="http://www.springframework.org/schema/beans">
                    <bean id="multipartResolver" class="org.springframework.web.multipart.support.StandardServletMultipartResolver"/>
                </beans>
                """,
              spec -> spec.path("src/main/webapp/WEB-INF/app-servlet.xml")
            ),
            //language=xml
            xml(
              """
                <?xml version="1.0" encoding="UTF-8"?>
                <web-app xmlns="https://jakarta.ee/xml/ns/jakartaee"
                         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                         xsi:schemaLocation="https://jakarta.ee/xml/ns/jakartaee https://jakarta.ee/xml/ns/jakartaee/web-app_6_0.xsd"
                         version="6.0">
                    <servlet>
                        <servlet-name>app</servlet-name>
                        <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                    </servlet>
                </web-app>
                """,
              """
                <?xml version="1.0" encoding="UTF-8"?>
                <web-app xmlns="https://jakarta.ee/xml/ns/jakartaee"
                         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                         xsi:schemaLocation="https://jakarta.ee/xml/ns/jakartaee https://jakarta.ee/xml/ns/jakartaee/web-app_6_0.xsd"
                         version="6.0">
                    <servlet>
                        <servlet-name>app</servlet-name>
                        <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                        <multipart-config>
                            <max-request-size>10485760</max-request-size>
                        </multipart-config>
                    </servlet>
                </web-app>
                """,
              spec -> spec.path("src/main/webapp/WEB-INF/web.xml")
            )
          )
        );
    }
}
