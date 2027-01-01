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
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.mavenProject;
import static org.openrewrite.xml.Assertions.xml;

class MigrateCommonsMultipartResolverTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new MigrateCommonsMultipartResolver());
    }

    @DocumentExample
    @Test
    void resolverOfServlet() {
        rewriteRun(
          //language=xml
          xml(
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <beans xmlns="http://www.springframework.org/schema/beans"
                     xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                     xsi:schemaLocation="http://www.springframework.org/schema/beans http://www.springframework.org/schema/beans/spring-beans.xsd">
                  <bean id="multipartResolver" class="org.springframework.web.multipart.commons.CommonsMultipartResolver">
                      <property name="maxUploadSize" value="10485760"/>
                      <property name="maxInMemorySize" value="4096"/>
                      <property name="defaultEncoding" value="UTF-8"/>
                  </bean>
              </beans>
              """,
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <beans xmlns="http://www.springframework.org/schema/beans"
                     xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                     xsi:schemaLocation="http://www.springframework.org/schema/beans http://www.springframework.org/schema/beans/spring-beans.xsd">
                  <bean id="multipartResolver" class="org.springframework.web.multipart.support.StandardServletMultipartResolver"/>
              </beans>
              """,
            spec -> spec.path("src/main/webapp/WEB-INF/orders-servlet.xml")
          ),
          //language=xml
          xml(
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1">
                  <filter>
                      <filter-name>encodingFilter</filter-name>
                      <filter-class>org.springframework.web.filter.CharacterEncodingFilter</filter-class>
                      <init-param>
                          <param-name>encoding</param-name>
                          <param-value>UTF-8</param-value>
                      </init-param>
                  </filter>
                  <servlet>
                      <servlet-name>orders</servlet-name>
                      <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                      <load-on-startup>1</load-on-startup>
                  </servlet>
              </web-app>
              """,
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1">
                  <filter>
                      <filter-name>encodingFilter</filter-name>
                      <filter-class>org.springframework.web.filter.CharacterEncodingFilter</filter-class>
                      <init-param>
                          <param-name>encoding</param-name>
                          <param-value>UTF-8</param-value>
                      </init-param>
                  </filter>
                  <servlet>
                      <servlet-name>orders</servlet-name>
                      <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                      <load-on-startup>1</load-on-startup>
                      <multipart-config>
                          <max-request-size>10485760</max-request-size>
                          <file-size-threshold>4096</file-size-threshold>
                      </multipart-config>
                  </servlet>
              </web-app>
              """,
            spec -> spec.path("src/main/webapp/WEB-INF/web.xml")
          )
        );
    }

    @Test
    void contextConfigLocation() {
        rewriteRun(
          //language=xml
          xml(
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <beans xmlns="http://www.springframework.org/schema/beans"
                     xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                     xsi:schemaLocation="http://www.springframework.org/schema/beans http://www.springframework.org/schema/beans/spring-beans.xsd">
                  <bean id="multipartResolver" class="org.springframework.web.multipart.commons.CommonsMultipartResolver">
                      <property name="maxUploadSizePerFile" value="1048576"/>
                      <property name="maxUploadSize" value="10485760"/>
                  </bean>
              </beans>
              """,
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <beans xmlns="http://www.springframework.org/schema/beans"
                     xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                     xsi:schemaLocation="http://www.springframework.org/schema/beans http://www.springframework.org/schema/beans/spring-beans.xsd">
                  <bean id="multipartResolver" class="org.springframework.web.multipart.support.StandardServletMultipartResolver"/>
              </beans>
              """,
            spec -> spec.path("src/main/resources/spring/mvc.xml")
          ),
          //language=xml
          xml(
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1">
                  <servlet>
                      <servlet-name>app</servlet-name>
                      <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                      <init-param>
                          <param-name>contextConfigLocation</param-name>
                          <param-value>classpath:spring/mvc.xml</param-value>
                      </init-param>
                      <load-on-startup>1</load-on-startup>
                  </servlet>
                  <servlet>
                      <servlet-name>other</servlet-name>
                      <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                      <load-on-startup>1</load-on-startup>
                  </servlet>
              </web-app>
              """,
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1">
                  <servlet>
                      <servlet-name>app</servlet-name>
                      <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                      <init-param>
                          <param-name>contextConfigLocation</param-name>
                          <param-value>classpath:spring/mvc.xml</param-value>
                      </init-param>
                      <load-on-startup>1</load-on-startup>
                      <multipart-config>
                          <max-file-size>1048576</max-file-size>
                          <max-request-size>10485760</max-request-size>
                      </multipart-config>
                  </servlet>
                  <servlet>
                      <servlet-name>other</servlet-name>
                      <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                      <load-on-startup>1</load-on-startup>
                  </servlet>
              </web-app>
              """,
            spec -> spec.path("src/main/webapp/WEB-INF/web.xml")
          )
        );
    }

    @Test
    void sharedByAllServlets() {
        rewriteRun(
          //language=xml
          xml(
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <beans xmlns="http://www.springframework.org/schema/beans"
                     xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                     xsi:schemaLocation="http://www.springframework.org/schema/beans http://www.springframework.org/schema/beans/spring-beans.xsd">
                  <bean id="multipartResolver" class="org.springframework.web.multipart.commons.CommonsMultipartResolver">
                      <property name="maxUploadSize" value="10485760"/>
                  </bean>
              </beans>
              """,
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <beans xmlns="http://www.springframework.org/schema/beans"
                     xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                     xsi:schemaLocation="http://www.springframework.org/schema/beans http://www.springframework.org/schema/beans/spring-beans.xsd">
                  <bean id="multipartResolver" class="org.springframework.web.multipart.support.StandardServletMultipartResolver"/>
              </beans>
              """,
            spec -> spec.path("src/main/webapp/WEB-INF/applicationContext.xml")
          ),
          //language=xml
          xml(
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1">
                  <servlet>
                      <servlet-name>app</servlet-name>
                      <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                      <load-on-startup>1</load-on-startup>
                  </servlet>
                  <servlet>
                      <servlet-name>admin</servlet-name>
                      <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                      <load-on-startup>1</load-on-startup>
                  </servlet>
              </web-app>
              """,
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1">
                  <servlet>
                      <servlet-name>app</servlet-name>
                      <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                      <load-on-startup>1</load-on-startup>
                      <multipart-config>
                          <max-request-size>10485760</max-request-size>
                      </multipart-config>
                  </servlet>
                  <servlet>
                      <servlet-name>admin</servlet-name>
                      <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                      <load-on-startup>1</load-on-startup>
                      <multipart-config>
                          <max-request-size>10485760</max-request-size>
                      </multipart-config>
                  </servlet>
              </web-app>
              """,
            spec -> spec.path("src/main/webapp/WEB-INF/web.xml")
          )
        );
    }

    @Test
    void noLimits() {
        rewriteRun(
          //language=xml
          xml(
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <beans xmlns="http://www.springframework.org/schema/beans"
                     xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                     xsi:schemaLocation="http://www.springframework.org/schema/beans http://www.springframework.org/schema/beans/spring-beans.xsd">
                  <bean id="multipartResolver" class="org.springframework.web.multipart.commons.CommonsMultipartResolver">
                      <property name="resolveLazily" value="true"/>
                  </bean>
              </beans>
              """,
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <beans xmlns="http://www.springframework.org/schema/beans"
                     xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                     xsi:schemaLocation="http://www.springframework.org/schema/beans http://www.springframework.org/schema/beans/spring-beans.xsd">
                  <bean id="multipartResolver" class="org.springframework.web.multipart.support.StandardServletMultipartResolver">
                      <property name="resolveLazily" value="true"/>
                  </bean>
              </beans>
              """,
            spec -> spec.path("src/main/webapp/WEB-INF/app-servlet.xml")
          ),
          //language=xml
          xml(
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1">
                  <servlet>
                      <servlet-name>app</servlet-name>
                      <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                      <load-on-startup>1</load-on-startup>
                  </servlet>
              </web-app>
              """,
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1">
                  <servlet>
                      <servlet-name>app</servlet-name>
                      <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                      <load-on-startup>1</load-on-startup>
                      <multipart-config/>
                  </servlet>
              </web-app>
              """,
            spec -> spec.path("src/main/webapp/WEB-INF/web.xml")
          )
        );
    }

    @Test
    void otherNotations() {
        rewriteRun(
          //language=xml
          xml(
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <beans xmlns="http://www.springframework.org/schema/beans"
                     xmlns:p="http://www.springframework.org/schema/p"
                     xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                     xsi:schemaLocation="http://www.springframework.org/schema/beans http://www.springframework.org/schema/beans/spring-beans.xsd">
                  <bean id="multipartResolver" class="org.springframework.web.multipart.commons.CommonsMultipartResolver" p:maxInMemorySize="4096">
                      <!-- 10 MB -->
                      <property name="maxUploadSize">
                          <value>10485760</value>
                      </property>
                  </bean>
              </beans>
              """,
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <beans xmlns="http://www.springframework.org/schema/beans"
                     xmlns:p="http://www.springframework.org/schema/p"
                     xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                     xsi:schemaLocation="http://www.springframework.org/schema/beans http://www.springframework.org/schema/beans/spring-beans.xsd">
                  <bean id="multipartResolver" class="org.springframework.web.multipart.support.StandardServletMultipartResolver"/>
              </beans>
              """,
            spec -> spec.path("src/main/webapp/WEB-INF/app-servlet.xml")
          ),
          //language=xml
          xml(
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1">
                  <servlet>
                      <servlet-name>app</servlet-name>
                      <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                      <load-on-startup>1</load-on-startup>
                  </servlet>
              </web-app>
              """,
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1">
                  <servlet>
                      <servlet-name>app</servlet-name>
                      <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                      <load-on-startup>1</load-on-startup>
                      <multipart-config>
                          <max-request-size>10485760</max-request-size>
                          <file-size-threshold>4096</file-size-threshold>
                      </multipart-config>
                  </servlet>
              </web-app>
              """,
            spec -> spec.path("src/main/webapp/WEB-INF/web.xml")
          )
        );
    }

    @Test
    void keepsExistingMultipartConfig() {
        rewriteRun(
          //language=xml
          xml(
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <beans xmlns="http://www.springframework.org/schema/beans"
                     xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                     xsi:schemaLocation="http://www.springframework.org/schema/beans http://www.springframework.org/schema/beans/spring-beans.xsd">
                  <bean id="multipartResolver" class="org.springframework.web.multipart.commons.CommonsMultipartResolver">
                      <property name="maxUploadSize" value="10485760"/>
                  </bean>
              </beans>
              """,
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <beans xmlns="http://www.springframework.org/schema/beans"
                     xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                     xsi:schemaLocation="http://www.springframework.org/schema/beans http://www.springframework.org/schema/beans/spring-beans.xsd">
                  <bean id="multipartResolver" class="org.springframework.web.multipart.support.StandardServletMultipartResolver"/>
              </beans>
              """,
            spec -> spec.path("src/main/webapp/WEB-INF/app-servlet.xml")
          ),
          //language=xml
          xml(
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1">
                  <servlet>
                      <servlet-name>app</servlet-name>
                      <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                      <load-on-startup>1</load-on-startup>
                      <multipart-config>
                          <max-request-size>2048</max-request-size>
                      </multipart-config>
                  </servlet>
              </web-app>
              """,
            spec -> spec.path("src/main/webapp/WEB-INF/web.xml")
          )
        );
    }

    @Test
    void webXmlOfEachDeployment() {
        rewriteRun(
          mavenProject("app",
            //language=xml
            xml(
              """
                <?xml version="1.0" encoding="UTF-8"?>
                <beans xmlns="http://www.springframework.org/schema/beans"
                       xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                       xsi:schemaLocation="http://www.springframework.org/schema/beans http://www.springframework.org/schema/beans/spring-beans.xsd">
                    <bean id="multipartResolver" class="org.springframework.web.multipart.commons.CommonsMultipartResolver">
                        <property name="maxUploadSize" value="10485760"/>
                    </bean>
                </beans>
                """,
              """
                <?xml version="1.0" encoding="UTF-8"?>
                <beans xmlns="http://www.springframework.org/schema/beans"
                       xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                       xsi:schemaLocation="http://www.springframework.org/schema/beans http://www.springframework.org/schema/beans/spring-beans.xsd">
                    <bean id="multipartResolver" class="org.springframework.web.multipart.support.StandardServletMultipartResolver"/>
                </beans>
                """,
              spec -> spec.path("src/main/webapp/WEB-INF/app-servlet.xml")
            ),
            //language=xml
            xml(
              """
                <?xml version="1.0" encoding="UTF-8"?>
                <web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1">
                    <servlet>
                        <servlet-name>app</servlet-name>
                        <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                        <load-on-startup>1</load-on-startup>
                    </servlet>
                </web-app>
                """,
              """
                <?xml version="1.0" encoding="UTF-8"?>
                <web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1">
                    <servlet>
                        <servlet-name>app</servlet-name>
                        <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                        <load-on-startup>1</load-on-startup>
                        <multipart-config>
                            <max-request-size>10485760</max-request-size>
                        </multipart-config>
                    </servlet>
                </web-app>
                """,
              spec -> spec.path("src/main/webapp/WEB-INF/web.xml")
            )
          ),
          //language=xml
          xml(
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1">
                  <servlet>
                      <servlet-name>app</servlet-name>
                      <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                      <load-on-startup>1</load-on-startup>
                  </servlet>
              </web-app>
              """,
            """
              <?xml version="1.0" encoding="UTF-8"?>
              <web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1">
                  <servlet>
                      <servlet-name>app</servlet-name>
                      <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                      <load-on-startup>1</load-on-startup>
                      <multipart-config>
                          <max-request-size>10485760</max-request-size>
                      </multipart-config>
                  </servlet>
              </web-app>
              """,
            spec -> spec.path("deploy/PROD/web.xml")
          )
        );
    }

    @Nested
    class NoChange {

        @Test
        void servletNotFound() {
            rewriteRun(
              //language=xml
              xml(
                """
                  <?xml version="1.0" encoding="UTF-8"?>
                  <beans xmlns="http://www.springframework.org/schema/beans"
                         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                         xsi:schemaLocation="http://www.springframework.org/schema/beans http://www.springframework.org/schema/beans/spring-beans.xsd">
                      <bean id="multipartResolver" class="org.springframework.web.multipart.commons.CommonsMultipartResolver">
                          <property name="maxUploadSize" value="10485760"/>
                      </bean>
                  </beans>
                  """,
                spec -> spec.path("src/main/webapp/WEB-INF/app-servlet.xml")
              ),
              //language=xml
              xml(
                """
                  <?xml version="1.0" encoding="UTF-8"?>
                  <web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1">
                      <servlet>
                          <servlet-name>other</servlet-name>
                          <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                          <load-on-startup>1</load-on-startup>
                      </servlet>
                  </web-app>
                  """,
                spec -> spec.path("src/main/webapp/WEB-INF/web.xml")
              )
            );
        }

        @Test
        void servletOfAnotherProject() {
            rewriteRun(
              mavenProject("a",
                //language=xml
                xml(
                  """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <beans xmlns="http://www.springframework.org/schema/beans"
                           xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                           xsi:schemaLocation="http://www.springframework.org/schema/beans http://www.springframework.org/schema/beans/spring-beans.xsd">
                        <bean id="multipartResolver" class="org.springframework.web.multipart.commons.CommonsMultipartResolver">
                            <property name="maxUploadSize" value="10485760"/>
                        </bean>
                    </beans>
                    """,
                  spec -> spec.path("src/main/webapp/WEB-INF/app-servlet.xml")
                )
              ),
              mavenProject("b",
                //language=xml
                xml(
                  """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1">
                        <servlet>
                            <servlet-name>app</servlet-name>
                            <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                            <load-on-startup>1</load-on-startup>
                        </servlet>
                    </web-app>
                    """,
                  spec -> spec.path("src/main/webapp/WEB-INF/web.xml")
                )
              )
            );
        }

        @Test
        void propertyPlaceholder() {
            rewriteRun(
              //language=xml
              xml(
                """
                  <?xml version="1.0" encoding="UTF-8"?>
                  <beans xmlns="http://www.springframework.org/schema/beans"
                         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                         xsi:schemaLocation="http://www.springframework.org/schema/beans http://www.springframework.org/schema/beans/spring-beans.xsd">
                      <bean id="multipartResolver" class="org.springframework.web.multipart.commons.CommonsMultipartResolver">
                          <property name="maxUploadSize" value="${upload.max}"/>
                      </bean>
                  </beans>
                  """,
                spec -> spec.path("src/main/webapp/WEB-INF/app-servlet.xml")
              ),
              //language=xml
              xml(
                """
                  <?xml version="1.0" encoding="UTF-8"?>
                  <web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1">
                      <servlet>
                          <servlet-name>app</servlet-name>
                          <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                          <load-on-startup>1</load-on-startup>
                      </servlet>
                  </web-app>
                  """,
                spec -> spec.path("src/main/webapp/WEB-INF/web.xml")
              )
            );
        }

        @Test
        void uploadTempDir() {
            rewriteRun(
              //language=xml
              xml(
                """
                  <?xml version="1.0" encoding="UTF-8"?>
                  <beans xmlns="http://www.springframework.org/schema/beans"
                         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                         xsi:schemaLocation="http://www.springframework.org/schema/beans http://www.springframework.org/schema/beans/spring-beans.xsd">
                      <bean id="multipartResolver" class="org.springframework.web.multipart.commons.CommonsMultipartResolver">
                          <property name="uploadTempDir" value="file:/var/uploads"/>
                      </bean>
                  </beans>
                  """,
                spec -> spec.path("src/main/webapp/WEB-INF/app-servlet.xml")
              ),
              //language=xml
              xml(
                """
                  <?xml version="1.0" encoding="UTF-8"?>
                  <web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1">
                      <servlet>
                          <servlet-name>app</servlet-name>
                          <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                          <load-on-startup>1</load-on-startup>
                      </servlet>
                  </web-app>
                  """,
                spec -> spec.path("src/main/webapp/WEB-INF/web.xml")
              )
            );
        }

        @Test
        void encodingNotSetByFilter() {
            rewriteRun(
              //language=xml
              xml(
                """
                  <?xml version="1.0" encoding="UTF-8"?>
                  <beans xmlns="http://www.springframework.org/schema/beans"
                         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                         xsi:schemaLocation="http://www.springframework.org/schema/beans http://www.springframework.org/schema/beans/spring-beans.xsd">
                      <bean id="multipartResolver" class="org.springframework.web.multipart.commons.CommonsMultipartResolver">
                          <property name="defaultEncoding" value="UTF-8"/>
                      </bean>
                  </beans>
                  """,
                spec -> spec.path("src/main/webapp/WEB-INF/app-servlet.xml")
              ),
              //language=xml
              xml(
                """
                  <?xml version="1.0" encoding="UTF-8"?>
                  <web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1">
                      <servlet>
                          <servlet-name>app</servlet-name>
                          <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                          <load-on-startup>1</load-on-startup>
                      </servlet>
                  </web-app>
                  """,
                spec -> spec.path("src/main/webapp/WEB-INF/web.xml")
              )
            );
        }

        @Test
        void differentLimitsForOneServlet() {
            rewriteRun(
              //language=xml
              xml(
                """
                  <?xml version="1.0" encoding="UTF-8"?>
                  <beans xmlns="http://www.springframework.org/schema/beans"
                         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                         xsi:schemaLocation="http://www.springframework.org/schema/beans http://www.springframework.org/schema/beans/spring-beans.xsd">
                      <bean id="multipartResolver" class="org.springframework.web.multipart.commons.CommonsMultipartResolver">
                          <property name="maxUploadSize" value="10485760"/>
                      </bean>
                  </beans>
                  """,
                spec -> spec.path("src/main/webapp/WEB-INF/upload.xml")
              ),
              //language=xml
              xml(
                """
                  <?xml version="1.0" encoding="UTF-8"?>
                  <beans xmlns="http://www.springframework.org/schema/beans"
                         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                         xsi:schemaLocation="http://www.springframework.org/schema/beans http://www.springframework.org/schema/beans/spring-beans.xsd">
                      <bean id="multipartResolver" class="org.springframework.web.multipart.commons.CommonsMultipartResolver">
                          <property name="maxUploadSize" value="104857600"/>
                      </bean>
                  </beans>
                  """,
                spec -> spec.path("src/main/webapp/WEB-INF/large-upload.xml")
              ),
              //language=xml
              xml(
                """
                  <?xml version="1.0" encoding="UTF-8"?>
                  <web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1">
                      <servlet>
                          <servlet-name>app</servlet-name>
                          <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
                          <load-on-startup>1</load-on-startup>
                      </servlet>
                  </web-app>
                  """,
                spec -> spec.path("src/main/webapp/WEB-INF/web.xml")
              )
            );
        }

        @Test
        void documentWithoutRoot() {
            rewriteRun(
              xml(
                """
                  <%@ page contentType="text/html;charset=UTF-8" %>
                  """,
                spec -> spec.path("src/main/webapp/WEB-INF/jsp/include.jsp")
              )
            );
        }
    }
}
