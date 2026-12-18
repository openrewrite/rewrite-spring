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
import org.openrewrite.test.SourceSpecs;

import static org.openrewrite.java.Assertions.mavenProject;
import static org.openrewrite.java.Assertions.srcMainResources;
import static org.openrewrite.maven.Assertions.pomXml;
import static org.openrewrite.test.SourceSpecs.text;

class MigrateThymeleafWebExpressionObjectsTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipeFromResources("org.openrewrite.java.spring.boot3.MigrateThymeleafWebExpressionObjects");
    }

    private static SourceSpecs thymeleafPom() {
        return pomXml(
          """
            <project>
                <groupId>com.example</groupId>
                <artifactId>demo</artifactId>
                <version>0.0.1</version>
                <dependencies>
                    <dependency>
                        <groupId>org.thymeleaf</groupId>
                        <artifactId>thymeleaf</artifactId>
                        <version>3.0.15.RELEASE</version>
                    </dependency>
                </dependencies>
            </project>
            """
        );
    }

    @DocumentExample
    @Test
    void remoteUser() {
        rewriteRun(
          mavenProject("demo",
            thymeleafPom(),
            srcMainResources(
              text(
                """
                  <h1 th:inline="text">Hello [[${#httpServletRequest.remoteUser}]]!</h1>
                  <p th:text="${#request.getRemoteUser()}"></p>
                  """,
                """
                  <h1 th:inline="text">Hello [[${#ctx.exchange.principal?.name}]]!</h1>
                  <p th:text="${#ctx.exchange.principal?.name}"></p>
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
            thymeleafPom(),
            srcMainResources(
              text(
                """
                  <li th:classappend="${#httpServletRequest.requestURI == '/owners'} ? 'active'"></li>
                  <script th:inline="javascript">var ctx = /*[[${#request.contextPath}]]*/ '';</script>
                  <input th:value="${#request.getParameter('q')}"/>
                  <p th:text="${#httpServletRequest.queryString}"></p>
                  <p th:text="${#request.getAttribute('message')}"></p>
                  <p th:text="${#session.getAttribute('SPRING_SECURITY_LAST_EXCEPTION')}"></p>
                  <p th:text="${#httpSession.getAttribute('cart')}"></p>
                  <p th:text="${#servletContext.getAttribute('version')}"></p>
                  """,
                """
                  <li th:classappend="${#ctx.exchange.request.requestURI == '/owners'} ? 'active'"></li>
                  <script th:inline="javascript">var ctx = /*[[${#ctx.exchange.request.contextPath}]]*/ '';</script>
                  <input th:value="${#ctx.exchange.request.getParameterValue('q')}"/>
                  <p th:text="${#ctx.exchange.request.queryString}"></p>
                  <p th:text="${#ctx.exchange.getAttributeValue('message')}"></p>
                  <p th:text="${#ctx.exchange.session.getAttributeValue('SPRING_SECURITY_LAST_EXCEPTION')}"></p>
                  <p th:text="${#ctx.exchange.session.getAttributeValue('cart')}"></p>
                  <p th:text="${#ctx.exchange.application.getAttributeValue('version')}"></p>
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
            thymeleafPom(),
            srcMainResources(
              text(
                """
                  <p th:text="${#response.status}"></p>
                  <style>#request.active { color: red; }</style>
                  """,
                """
                  <p th:text="~~>${#response.status}"></p>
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
            pomXml(
              """
                <project>
                    <groupId>com.example</groupId>
                    <artifactId>demo</artifactId>
                    <version>0.0.1</version>
                </project>
                """
            ),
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
