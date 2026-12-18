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
package org.openrewrite.java.spring.security6;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.java;

class PermitNonRequestDispatchesTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new PermitNonRequestDispatches())
          .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(),
            "spring-context-6",
            "spring-beans-6",
            "spring-web-6",
            "jakarta.servlet-api-6",
            "spring-security-config-6.0",
            "spring-security-web-6.0"));
    }

    @DocumentExample
    @Test
    void lambda() {
        rewriteRun(
          java(
            """
              import org.springframework.context.annotation.Bean;
              import org.springframework.security.config.annotation.web.builders.HttpSecurity;
              import org.springframework.security.web.SecurityFilterChain;

              class SecurityConfig {
                  @Bean
                  SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                      http.authorizeHttpRequests(authorize -> authorize
                              .requestMatchers("/", "/home").permitAll()
                              .anyRequest().authenticated());
                      return http.build();
                  }
              }
              """,
            """
              import jakarta.servlet.DispatcherType;
              import org.springframework.context.annotation.Bean;
              import org.springframework.security.config.annotation.web.builders.HttpSecurity;
              import org.springframework.security.web.SecurityFilterChain;

              class SecurityConfig {
                  @Bean
                  SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                      http.authorizeHttpRequests(authorize -> authorize.dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.INCLUDE, DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
                              .requestMatchers("/", "/home").permitAll()
                              .anyRequest().authenticated());
                      return http.build();
                  }
              }
              """
          )
        );
    }

    @Test
    void lambdaWithBlockBody() {
        rewriteRun(
          java(
            """
              import org.springframework.context.annotation.Bean;
              import org.springframework.security.config.annotation.web.builders.HttpSecurity;
              import org.springframework.security.web.SecurityFilterChain;

              class SecurityConfig {
                  @Bean
                  SecurityFilterChain filterChain(HttpSecurity http, String[] open) throws Exception {
                      http.authorizeHttpRequests(authorize -> {
                          for (String url : open) {
                              authorize.requestMatchers(url).permitAll();
                          }
                          authorize.anyRequest().authenticated();
                      });
                      return http.build();
                  }
              }
              """,
            """
              import jakarta.servlet.DispatcherType;
              import org.springframework.context.annotation.Bean;
              import org.springframework.security.config.annotation.web.builders.HttpSecurity;
              import org.springframework.security.web.SecurityFilterChain;

              class SecurityConfig {
                  @Bean
                  SecurityFilterChain filterChain(HttpSecurity http, String[] open) throws Exception {
                      http.authorizeHttpRequests(authorize -> {
                          authorize.dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.INCLUDE, DispatcherType.ASYNC, DispatcherType.ERROR).permitAll();
                          for (String url : open) {
                              authorize.requestMatchers(url).permitAll();
                          }
                          authorize.anyRequest().authenticated();
                      });
                      return http.build();
                  }
              }
              """
          )
        );
    }

    @Test
    void chained() {
        rewriteRun(
          java(
            """
              import org.springframework.context.annotation.Bean;
              import org.springframework.security.config.annotation.web.builders.HttpSecurity;
              import org.springframework.security.web.SecurityFilterChain;

              class SecurityConfig {
                  @Bean
                  SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                      http
                          .authorizeHttpRequests()
                          .requestMatchers("/login").permitAll()
                          .anyRequest().authenticated();
                      return http.build();
                  }
              }
              """,
            """
              import jakarta.servlet.DispatcherType;
              import org.springframework.context.annotation.Bean;
              import org.springframework.security.config.annotation.web.builders.HttpSecurity;
              import org.springframework.security.web.SecurityFilterChain;

              class SecurityConfig {
                  @Bean
                  SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                      http
                          .authorizeHttpRequests().dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.INCLUDE, DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
                          .requestMatchers("/login").permitAll()
                          .anyRequest().authenticated();
                      return http.build();
                  }
              }
              """
          )
        );
    }

    @Test
    void registryVariableOnlyOnce() {
        rewriteRun(
          java(
            """
              import org.springframework.context.annotation.Bean;
              import org.springframework.security.config.annotation.web.builders.HttpSecurity;
              import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
              import org.springframework.security.web.SecurityFilterChain;

              class SecurityConfig {
                  @Bean
                  SecurityFilterChain filterChain(HttpSecurity http, String[] open) throws Exception {
                      AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry registry = http.authorizeHttpRequests();
                      for (String url : open) {
                          registry.requestMatchers(url).permitAll();
                      }
                      http.authorizeHttpRequests().anyRequest().authenticated();
                      return http.build();
                  }
              }
              """,
            """
              import jakarta.servlet.DispatcherType;
              import org.springframework.context.annotation.Bean;
              import org.springframework.security.config.annotation.web.builders.HttpSecurity;
              import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
              import org.springframework.security.web.SecurityFilterChain;

              class SecurityConfig {
                  @Bean
                  SecurityFilterChain filterChain(HttpSecurity http, String[] open) throws Exception {
                      AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry registry = http.authorizeHttpRequests().dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.INCLUDE, DispatcherType.ASYNC, DispatcherType.ERROR).permitAll();
                      for (String url : open) {
                          registry.requestMatchers(url).permitAll();
                      }
                      http.authorizeHttpRequests().anyRequest().authenticated();
                      return http.build();
                  }
              }
              """
          )
        );
    }

    @Test
    void eachFilterChain() {
        rewriteRun(
          java(
            """
              import org.springframework.context.annotation.Bean;
              import org.springframework.security.config.annotation.web.builders.HttpSecurity;
              import org.springframework.security.web.SecurityFilterChain;

              class SecurityConfig {
                  @Bean
                  SecurityFilterChain api(HttpSecurity http) throws Exception {
                      http.securityMatcher("/api/**")
                          .authorizeHttpRequests(authorize -> authorize.anyRequest().hasRole("API"));
                      return http.build();
                  }

                  @Bean
                  SecurityFilterChain web(HttpSecurity http) throws Exception {
                      http.authorizeHttpRequests(authorize -> authorize.anyRequest().authenticated());
                      return http.build();
                  }
              }
              """,
            """
              import jakarta.servlet.DispatcherType;
              import org.springframework.context.annotation.Bean;
              import org.springframework.security.config.annotation.web.builders.HttpSecurity;
              import org.springframework.security.web.SecurityFilterChain;

              class SecurityConfig {
                  @Bean
                  SecurityFilterChain api(HttpSecurity http) throws Exception {
                      http.securityMatcher("/api/**")
                          .authorizeHttpRequests(authorize -> authorize.dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.INCLUDE, DispatcherType.ASYNC, DispatcherType.ERROR).permitAll().anyRequest().hasRole("API"));
                      return http.build();
                  }

                  @Bean
                  SecurityFilterChain web(HttpSecurity http) throws Exception {
                      http.authorizeHttpRequests(authorize -> authorize.dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.INCLUDE, DispatcherType.ASYNC, DispatcherType.ERROR).permitAll().anyRequest().authenticated());
                      return http.build();
                  }
              }
              """
          )
        );
    }

    @Test
    void asPartOfSpringSecurity6Migration() {
        rewriteRun(
          spec -> spec.recipeFromResources("org.openrewrite.java.spring.security6.UpgradeSpringSecurity_6_0")
            .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(),
              "spring-core-5.3",
              "spring-context-5.3",
              "spring-beans-5.3",
              "spring-web-5.3",
              "spring-security-web-5.8",
              "spring-security-config-5.8",
              "spring-security-core-5.8")),
          java(
            """
              import org.springframework.context.annotation.Bean;
              import org.springframework.security.config.annotation.web.builders.HttpSecurity;
              import org.springframework.security.web.SecurityFilterChain;

              class SecurityConfig {
                  @Bean
                  SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                      http
                          .authorizeRequests()
                              .antMatchers("/", "/home").permitAll()
                              .anyRequest().authenticated()
                              .and()
                          .formLogin();
                      return http.build();
                  }
              }
              """,
            """
              import jakarta.servlet.DispatcherType;
              import org.springframework.context.annotation.Bean;
              import org.springframework.security.config.annotation.web.builders.HttpSecurity;
              import org.springframework.security.web.SecurityFilterChain;

              import static org.springframework.security.config.Customizer.withDefaults;

              class SecurityConfig {
                  @Bean
                  SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                      http
                              .authorizeHttpRequests(requests -> requests.dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.INCLUDE, DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
                                      .requestMatchers("/", "/home").permitAll()
                                      .anyRequest().authenticated())
                              .formLogin(withDefaults());
                      return http.build();
                  }
              }
              """
          )
        );
    }

    @Nested
    class NoChange {

        @Test
        void dispatcherTypesAlreadyChosen() {
            rewriteRun(
              java(
                """
                  import jakarta.servlet.DispatcherType;
                  import org.springframework.context.annotation.Bean;
                  import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                  import org.springframework.security.web.SecurityFilterChain;

                  class SecurityConfig {
                      @Bean
                      SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                          http.authorizeHttpRequests(authorize -> authorize
                                  .dispatcherTypeMatchers(DispatcherType.ERROR).hasRole("ADMIN")
                                  .anyRequest().authenticated());
                          return http.build();
                      }
                  }
                  """
              )
            );
        }

        @Test
        void optedInToFilterAllDispatcherTypes() {
            rewriteRun(
              java(
                """
                  import org.springframework.context.annotation.Bean;
                  import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                  import org.springframework.security.web.SecurityFilterChain;

                  class SecurityConfig {
                      @Bean
                      SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                          http.authorizeHttpRequests(authorize -> authorize
                                  .shouldFilterAllDispatcherTypes(true)
                                  .anyRequest().authenticated());
                          return http.build();
                      }
                  }
                  """
              )
            );
        }

        @Test
        void everythingPermitted() {
            rewriteRun(
              java(
                """
                  import org.springframework.context.annotation.Bean;
                  import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                  import org.springframework.security.web.SecurityFilterChain;

                  class SecurityConfig {
                      @Bean
                      SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                          http.authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll());
                          return http.build();
                      }
                  }
                  """
              )
            );
        }

        @Test
        void customizerMethodReference() {
            rewriteRun(
              java(
                """
                  import org.springframework.context.annotation.Bean;
                  import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                  import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
                  import org.springframework.security.web.SecurityFilterChain;

                  class SecurityConfig {
                      @Bean
                      SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                          http.authorizeHttpRequests(this::rules);
                          return http.build();
                      }

                      void rules(AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry authorize) {
                          authorize.anyRequest().permitAll();
                      }
                  }
                  """
              )
            );
        }
    }
}
