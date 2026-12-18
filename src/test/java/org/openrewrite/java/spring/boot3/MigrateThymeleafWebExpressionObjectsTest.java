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
package org.openrewrite.java.spring.boot3;

import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.openrewrite.java.Assertions.mavenProject;
import static org.openrewrite.java.Assertions.srcMainResources;
import static org.openrewrite.maven.Assertions.pomXml;
import static org.openrewrite.test.SourceSpecs.text;

class MigrateThymeleafWebExpressionObjectsTest implements RewriteTest {

    private static final String THYMELEAF = """
          <dependency>
              <groupId>org.thymeleaf</groupId>
              <artifactId>thymeleaf</artifactId>
              <version>3.0.15.RELEASE</version>
          </dependency>
      """;

    private static final String SPRING_SECURITY = """
          <dependency>
              <groupId>org.springframework.security</groupId>
              <artifactId>spring-security-web</artifactId>
              <version>5.7.11</version>
          </dependency>
      """;

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipeFromResources("org.openrewrite.java.spring.boot3.MigrateThymeleafWebExpressionObjects");
    }

    private static String pom(String dependencies) {
        return """
          <project>
              <groupId>com.example</groupId>
              <artifactId>demo</artifactId>
              <version>0.0.1</version>
              <dependencies>
          %s    </dependencies>
          </project>
          """.formatted(dependencies);
    }

    @DocumentExample
    @Test
    void remoteUserThroughSpringSecurityDialect() {
        rewriteRun(
          mavenProject("demo",
            pomXml(
              pom(THYMELEAF + SPRING_SECURITY),
              spec -> spec.after(actual -> {
                  assertThat(actual).contains("<artifactId>thymeleaf-extras-springsecurity6</artifactId>");
                  return actual;
              })
            ),
            srcMainResources(
              text(
                """
                  <h1 th:inline="text">Hello [[${#httpServletRequest.remoteUser}]]!</h1>
                  <a th:if="${#request.getRemoteUser() == null}" th:href="@{/login}">Log in</a>
                  """,
                """
                  <h1 th:inline="text">Hello [[${(#authorization.expression('isAuthenticated()') ? #authentication.name : null)}]]!</h1>
                  <a th:if="${(#authorization.expression('isAuthenticated()') ? #authentication.name : null) == null}" th:href="@{/login}">Log in</a>
                  """,
                spec -> spec.path("templates/hello.html")
              )
            )
          )
        );
    }

    @Test
    void requestSessionAndApplication() {
        rewriteRun(
          mavenProject("demo",
            pomXml(pom(THYMELEAF)),
            srcMainResources(
              text(
                """
                  <li th:classappend="${#httpServletRequest.requestURI == '/owners'} ? 'active'"></li>
                  <script th:inline="javascript">var ctx = /*[[${#request.contextPath}]]*/ '';</script>
                  <p th:text="${#httpServletRequest.getQueryString()}"></p>
                  <p th:text="${#session.getAttribute('SPRING_SECURITY_LAST_EXCEPTION')}"></p>
                  <p th:text="${#httpSession.getAttribute( 'cart' )}"></p>
                  <p th:text="${#servletContext.getAttribute('version')}"></p>
                  """,
                """
                  <li th:classappend="${springRequestContext.requestUri == '/owners'} ? 'active'"></li>
                  <script th:inline="javascript">var ctx = /*[[${springRequestContext.contextPath}]]*/ '';</script>
                  <p th:text="${springRequestContext.queryString}"></p>
                  <p th:text="${session.SPRING_SECURITY_LAST_EXCEPTION}"></p>
                  <p th:text="${session.cart}"></p>
                  <p th:text="${application.version}"></p>
                  """,
                spec -> spec.path("templates/layout.html")
              )
            )
          )
        );
    }

    @Test
    void noReplacementIsMarked() {
        rewriteRun(
          mavenProject("demo",
            pomXml(pom(THYMELEAF)),
            srcMainResources(
              text(
                """
                  <p th:text="${#response.status}"></p>
                  <input th:value="${#request.getParameter('q')}"/>
                  <p th:text="${#httpServletRequest.remoteUser}"></p>
                  <style>#request.active { color: red; }</style>
                  """,
                """
                  <p th:text="~~>${#response.status}"></p>
                  <input th:value="~~>${#request.getParameter('q')}"/>
                  <p th:text="${~~>#httpServletRequest.remoteUser}"></p>
                  <style>#request.active { color: red; }</style>
                  """,
                spec -> spec.path("templates/error.html")
              )
            )
          )
        );
    }

    @Test
    void notThymeleaf() {
        rewriteRun(
          mavenProject("demo",
            pomXml(pom("")),
            srcMainResources(
              text(
                """
                  <p th:text="${#httpServletRequest.remoteUser}"></p>
                  """,
                spec -> spec.path("static/hello.html")
              )
            )
          )
        );
    }
}
