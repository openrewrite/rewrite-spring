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
package org.openrewrite.java.spring.security5;

import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.java.JavaParser;
import org.openrewrite.kotlin.KotlinParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.java;
import static org.openrewrite.kotlin.Assertions.kotlin;

class UseNewSecurityMatchersTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new UseNewSecurityMatchers())
                .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(),
                        "spring-context-5.3.+",
                        "spring-beans-5.3.+",
                        "spring-web-5.3.+",
                        "spring-security-web-5.7.+",
                        "spring-security-config-5.7.+"))
                .parser(KotlinParser.builder().classpathFromResources(new InMemoryExecutionContext(),
                        "spring-context-5.3.+",
                        "spring-beans-5.3.+",
                        "spring-web-5.3.+",
                        "spring-security-web-5.7.+",
                        "spring-security-config-5.7.+"));
    }

    @DocumentExample
    @Test
    void migrateAntMatcher() {
        //language=java
        rewriteRun(
                java(
                        """
                                package com.example;

                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
                                import org.springframework.security.web.SecurityFilterChain;

                                @Configuration
                                @EnableWebSecurity
                                class SecurityConfig {
                                    @Bean
                                    SecurityFilterChain securityFilterChain(HttpSecurity http) {
                                        http
                                                .antMatcher("/static/**")
                                                .authorizeHttpRequests((authz) -> authz
                                                        .mvcMatchers("/static/**").permitAll()
                                                );
                                        return http.build();
                                    }
                                }
                                """
                ,
                        """
                                package com.example;

                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
                                import org.springframework.security.web.SecurityFilterChain;

                                @Configuration
                                @EnableWebSecurity
                                class SecurityConfig {
                                    @Bean
                                    SecurityFilterChain securityFilterChain(HttpSecurity http) {
                                        http
                                                .securityMatcher("/static/**")
                                                .authorizeHttpRequests((authz) -> authz
                                                        .mvcMatchers("/static/**").permitAll()
                                                );
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void chainedCalls() {
        rewriteRun(
                //language=java
                java(
                        """
                                package com.example.demo;

                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.http.HttpMethod;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
                                import org.springframework.security.web.SecurityFilterChain;

                                @Configuration
                                @EnableWebSecurity
                                class SecurityConfig {
                                    @Bean
                                    SecurityFilterChain securityFilterChain(HttpSecurity http) {
                                        http.antMatcher("/**").authorizeRequests()
                                                .antMatchers(HttpMethod.POST, "/verify").access("hasRole('ROLE_USER')")
                                                .anyRequest().authenticated();
                                        return http.build();
                                    }
                                }
                                """,
                        """
                                package com.example.demo;

                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.http.HttpMethod;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
                                import org.springframework.security.web.SecurityFilterChain;

                                @Configuration
                                @EnableWebSecurity
                                class SecurityConfig {
                                    @Bean
                                    SecurityFilterChain securityFilterChain(HttpSecurity http) {
                                        http.securityMatcher("/**").authorizeRequests()
                                                .antMatchers(HttpMethod.POST, "/verify").access("hasRole('ROLE_USER')")
                                                .anyRequest().authenticated();
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void migrateRegexMatcher() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.web.SecurityFilterChain;

                                class SecurityConfig {
                                    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
                                        http.regexMatcher("/api/.*").authorizeRequests().anyRequest().authenticated();
                                        return http.build();
                                    }
                                }
                                """,
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.web.SecurityFilterChain;
                                import org.springframework.security.web.util.matcher.RegexRequestMatcher;

                                class SecurityConfig {
                                    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
                                        http.securityMatcher(new RegexRequestMatcher("/api/.*", null)).authorizeRequests().anyRequest().authenticated();
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void migrateRequestMatcher() {
        //language=java
        rewriteRun(
                spec -> spec.parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(),
                        "spring-security-web-5.8.+",
                        "spring-security-config-5.8.+")),
                java(
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.web.SecurityFilterChain;
                                import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

                                class SecurityConfig {
                                    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
                                        http.requestMatcher(new AntPathRequestMatcher("/actuator/**")).authorizeRequests().anyRequest().authenticated();
                                        return http.build();
                                    }
                                }
                                """,
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.web.SecurityFilterChain;
                                import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

                                class SecurityConfig {
                                    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
                                        http.securityMatcher(new AntPathRequestMatcher("/actuator/**")).authorizeRequests().anyRequest().authenticated();
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void togetherWithRequestMatchers() {
        //language=java
        rewriteRun(
                spec -> spec.recipes(new UseNewRequestMatchers(), new UseNewSecurityMatchers()),
                java(
                        """
                                package com.example;

                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
                                import org.springframework.security.web.SecurityFilterChain;

                                @Configuration
                                @EnableWebSecurity
                                class SecurityConfig {
                                    @Bean
                                    SecurityFilterChain securityFilterChain(HttpSecurity http) {
                                        http
                                                .antMatcher("/static/**")
                                                .authorizeHttpRequests((authz) -> authz
                                                        .mvcMatchers("/static/**").permitAll()
                                                );
                                        return http.build();
                                    }
                                }
                                """
                ,
                        """
                                package com.example;

                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
                                import org.springframework.security.web.SecurityFilterChain;

                                @Configuration
                                @EnableWebSecurity
                                class SecurityConfig {
                                    @Bean
                                    SecurityFilterChain securityFilterChain(HttpSecurity http) {
                                        http
                                                .securityMatcher("/static/**")
                                                .authorizeHttpRequests((authz) -> authz
                                                        .requestMatchers("/static/**").permitAll()
                                                );
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void kotlinAntMatcherBeforeLambdaDsl() {
        rewriteRun(
                //language=kotlin
                kotlin(
                        """
                                import org.springframework.security.config.Customizer.withDefaults
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity

                                class SecurityConfig {
                                    fun configure(http: HttpSecurity) {
                                        http.antMatcher("/**")
                                            .authorizeHttpRequests({requests ->requests
                                                .antMatchers("/api/user/sign-in").permitAll()
                                                .anyRequest().authenticated()})
                                            .cors(withDefaults())
                                            .csrf({ csrf ->csrf.disable()})
                                    }
                                }
                                """,
                        """
                                import org.springframework.security.config.Customizer.withDefaults
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity

                                class SecurityConfig {
                                    fun configure(http: HttpSecurity) {
                                        http.securityMatcher("/**")
                                            .authorizeHttpRequests({requests ->requests
                                                .antMatchers("/api/user/sign-in").permitAll()
                                                .anyRequest().authenticated()})
                                            .cors(withDefaults())
                                            .csrf({ csrf ->csrf.disable()})
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void kotlinNullSafeMvcMatcher() {
        rewriteRun(
                //language=kotlin
                kotlin(
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity

                                class SecurityConfig {
                                    fun configure(http: HttpSecurity?) {
                                        http?.mvcMatcher("/api/**")?.authorizeRequests()?.anyRequest()?.authenticated()
                                    }
                                }
                                """,
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity

                                class SecurityConfig {
                                    fun configure(http: HttpSecurity?) {
                                        http?.securityMatcher("/api/**")?.authorizeRequests()?.anyRequest()?.authenticated()
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void kotlinRegexMatcher() {
        rewriteRun(
                //language=kotlin
                kotlin(
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity

                                class SecurityConfig {
                                    fun configure(http: HttpSecurity?) {
                                        http?.regexMatcher("/api/.*")?.authorizeRequests()?.anyRequest()?.authenticated()
                                    }
                                }
                                """,
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                import org.springframework.security.web.util.matcher.RegexRequestMatcher

                                class SecurityConfig {
                                    fun configure(http: HttpSecurity?) {
                                        http?.securityMatcher(RegexRequestMatcher("/api/.*", null))?.authorizeRequests()?.anyRequest()?.authenticated()
                                    }
                                }
                                """
                )
        );
    }
}
