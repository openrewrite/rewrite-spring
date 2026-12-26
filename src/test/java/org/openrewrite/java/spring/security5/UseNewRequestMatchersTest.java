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

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.Issue;
import org.openrewrite.java.JavaParser;
import org.openrewrite.kotlin.KotlinParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.java;
import static org.openrewrite.kotlin.Assertions.kotlin;

class UseNewRequestMatchersTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new UseNewRequestMatchers())
                .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(),
                        "spring-context-5.3.+",
                        "spring-beans-5.3.+",
                        "spring-web-5.3.+",
                        "spring-security-web-5.8.+",
                        "spring-security-config-5.8.+"))
                .parser(KotlinParser.builder().classpathFromResources(new InMemoryExecutionContext(),
                        "spring-context-5.3.+",
                        "spring-beans-5.3.+",
                        "spring-web-5.3.+",
                        "spring-core-5.3.+",
                        "spring-security-core-5.8.+",
                        "spring-security-web-5.8.+",
                        "spring-security-config-5.8.+"));
    }

    @DocumentExample
    @Test
    void migratesMvcMatchersWithMvcPatterns() {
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
                                        http.authorizeHttpRequests(authz -> authz.mvcMatchers("/static/**").permitAll());
                                        return http.build();
                                    }
                                }
                                """,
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
                                        http.authorizeHttpRequests(authz -> authz.requestMatchers("/static/**").permitAll());
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void migratesMvcMatchersWithMvcPatternsAndHttpMethod() {
        //language=java
        rewriteRun(
                java(
                        """
                                package com.example;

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
                                        http.authorizeHttpRequests(authz -> authz.mvcMatchers(HttpMethod.GET, "/static/**").permitAll());
                                        return http.build();
                                    }
                                }
                                """
                ,
                        """
                                package com.example;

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
                                        http.authorizeHttpRequests(authz -> authz.requestMatchers(HttpMethod.GET, "/static/**").permitAll());
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void migratesRegexMatchersWithRegexPatterns() {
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
                                        http.authorizeHttpRequests(authz -> authz.regexMatchers("/static/.*", "/public/.*").permitAll());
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
                                import org.springframework.security.web.util.matcher.RegexRequestMatcher;

                                @Configuration
                                @EnableWebSecurity
                                class SecurityConfig {
                                    @Bean
                                    SecurityFilterChain securityFilterChain(HttpSecurity http) {
                                        http.authorizeHttpRequests(authz -> authz.requestMatchers(new RegexRequestMatcher("/static/.*", null), new RegexRequestMatcher("/public/.*", null)).permitAll());
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void migratesRegexMatchersWithRegexPatternsAndHttpMethod() {
        //language=java
        rewriteRun(
                java(
                        """
                                package com.example;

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
                                        http.authorizeHttpRequests(authz -> authz.regexMatchers(HttpMethod.GET, "/static/.*").permitAll());
                                        return http.build();
                                    }
                                }
                                """
                ,
                        """
                                package com.example;

                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.http.HttpMethod;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
                                import org.springframework.security.web.SecurityFilterChain;
                                import org.springframework.security.web.util.matcher.RegexRequestMatcher;

                                @Configuration
                                @EnableWebSecurity
                                class SecurityConfig {
                                    @Bean
                                    SecurityFilterChain securityFilterChain(HttpSecurity http) {
                                        http.authorizeHttpRequests(authz -> authz.requestMatchers(new RegexRequestMatcher("/static/.*", HttpMethod.GET.name())).permitAll());
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void keepsRegexMatchersWithPatternArray() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.web.SecurityFilterChain;

                                class SecurityConfig {
                                    SecurityFilterChain securityFilterChain(HttpSecurity http, String[] patterns) throws Exception {
                                        http.authorizeHttpRequests(authz -> authz.regexMatchers(patterns).permitAll());
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void migratesAntMatchersWithAntPatterns() {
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
                                        http.authorizeHttpRequests(authz -> authz.antMatchers("/static/**").permitAll());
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
                                        http.authorizeHttpRequests(authz -> authz.requestMatchers("/static/**").permitAll());
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void migratesAntMatchersWithHttpMethod() {
        //language=java
        rewriteRun(
                java(
                        """
                                package com.example;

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
                                        http.authorizeHttpRequests(authz -> authz.antMatchers(HttpMethod.GET).permitAll());
                                        return http.build();
                                    }
                                }
                                """
                ,
                        """
                                package com.example;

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
                                        http.authorizeHttpRequests(authz -> authz.requestMatchers(HttpMethod.GET).permitAll());
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void migratesAntMatchersWithAntPatternsAndHttpMethod() {
        //language=java
        rewriteRun(
                java(
                        """
                                package com.example;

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
                                        http.authorizeHttpRequests(authz -> authz.antMatchers(HttpMethod.GET, "/static/**").permitAll());
                                        return http.build();
                                    }
                                }
                                """
                ,
                        """
                                package com.example;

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
                                        http.authorizeHttpRequests(authz -> authz.requestMatchers(HttpMethod.GET, "/static/**").permitAll());
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void migratesAllTypesOfMatchers() {
        //language=java
        rewriteRun(
                java(
                        """
                                package com.example;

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
                                        http.authorizeHttpRequests(authz -> authz.regexMatchers("/api/admin/.*").hasRole("ADMIN")
                                                        .antMatchers(HttpMethod.GET, "/api/user/**").hasRole("USER")
                                                        .mvcMatchers(HttpMethod.PATCH).denyAll()
                                                        .anyRequest().authenticated()).csrf().ignoringAntMatchers("/admin/**");
                                        return http.build();
                                    }
                                }
                                """
                ,
                        """
                                package com.example;

                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.http.HttpMethod;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
                                import org.springframework.security.web.SecurityFilterChain;
                                import org.springframework.security.web.util.matcher.RegexRequestMatcher;

                                @Configuration
                                @EnableWebSecurity
                                class SecurityConfig {
                                    @Bean
                                    SecurityFilterChain securityFilterChain(HttpSecurity http) {
                                        http.authorizeHttpRequests(authz -> authz.requestMatchers(new RegexRequestMatcher("/api/admin/.*", null)).hasRole("ADMIN")
                                                        .requestMatchers(HttpMethod.GET, "/api/user/**").hasRole("USER")
                                                        .requestMatchers(HttpMethod.PATCH).denyAll()
                                                        .anyRequest().authenticated()).csrf().ignoringRequestMatchers("/admin/**");
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Issue("https://github.com/openrewrite/rewrite-spring/issues/463")
    @Test
    void shouldUseCorrectTypeAfterAuthorizeHttpRequestsChain() {
        //language=java
        rewriteRun(
                recipeSpec -> recipeSpec.recipes(new AuthorizeHttpRequests(), new UseNewRequestMatchers()),
                java(
                        """
                                import org.springframework.http.HttpMethod;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.web.SecurityFilterChain;

                                class SecurityConfig {
                                    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                                        http
                                            .authorizeRequests()
                                            .antMatchers(HttpMethod.OPTIONS, "/rest/**").permitAll()
                                            .antMatchers("/openapi").permitAll();
                                        return http.build();
                                    }
                                }
                                """,
                        """
                                import org.springframework.http.HttpMethod;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.web.SecurityFilterChain;

                                class SecurityConfig {
                                    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                                        http
                                            .authorizeHttpRequests()
                                            .requestMatchers(HttpMethod.OPTIONS, "/rest/**").permitAll()
                                            .requestMatchers("/openapi").permitAll();
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Issue("https://github.com/openrewrite/rewrite-spring/issues/463")
    @Test
    void shouldUseCorrectTypeAfterAuthorizeHttpRequestsChainDsl() {
        //language=java
        rewriteRun(
                recipeSpec -> recipeSpec.recipes(new AuthorizeHttpRequests(), new UseNewRequestMatchers()),
                java(
                        """
                                import org.springframework.http.HttpMethod;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.web.SecurityFilterChain;

                                class SecurityConfig {
                                    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                                        http
                                            .authorizeRequests(requests -> requests
                                            .antMatchers(HttpMethod.OPTIONS, "/rest/**").permitAll()
                                            .antMatchers("/openapi").permitAll());
                                        return http.build();
                                    }
                                }
                                """,
                        """
                                import org.springframework.http.HttpMethod;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.web.SecurityFilterChain;

                                class SecurityConfig {
                                    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                                        http
                                            .authorizeHttpRequests(requests -> requests
                                            .requestMatchers(HttpMethod.OPTIONS, "/rest/**").permitAll()
                                            .requestMatchers("/openapi").permitAll());
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Issue("https://github.com/openrewrite/rewrite-spring/issues/1201")
    @Test
    void migratesCsrfIgnoringAntMatchersWithoutOtherMatchers() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.web.SecurityFilterChain;

                                class SecurityConfig {
                                    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                                        http.csrf().ignoringAntMatchers("/admin/**");
                                        return http.build();
                                    }
                                }
                                """,
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.web.SecurityFilterChain;

                                class SecurityConfig {
                                    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                                        http.csrf().ignoringRequestMatchers("/admin/**");
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void noChangeWhenCsrfAlreadyUsesIgnoringRequestMatchers() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.web.SecurityFilterChain;

                                class SecurityConfig {
                                    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                                        http.csrf().ignoringRequestMatchers("/admin/**");
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void kotlinNullSafeCalls() {
        rewriteRun(
                //language=kotlin
                kotlin(
                        """
                                import org.springframework.http.HttpMethod
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity

                                class SecurityConfiguration {
                                    fun configure(http: HttpSecurity?) {
                                        http?.
                                        csrf()?.disable()?.
                                        authorizeRequests()?.
                                        antMatchers("/topicos")?.hasAuthority("LEITURA_ESCRITA")?.
                                        antMatchers(HttpMethod.POST,"/login")?.permitAll()?.
                                        mvcMatchers(HttpMethod.GET, "/swagger-ui/*")?.permitAll()?.
                                        anyRequest()?.
                                        authenticated()
                                    }
                                }
                                """,
                        """
                                import org.springframework.http.HttpMethod
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity

                                class SecurityConfiguration {
                                    fun configure(http: HttpSecurity?) {
                                        http?.
                                        csrf()?.disable()?.
                                        authorizeRequests()?.
                                        requestMatchers("/topicos")?.hasAuthority("LEITURA_ESCRITA")?.
                                        requestMatchers(HttpMethod.POST,"/login")?.permitAll()?.
                                        requestMatchers(HttpMethod.GET, "/swagger-ui/*")?.permitAll()?.
                                        anyRequest()?.
                                        authenticated()
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void kotlinNullSafeVarargs() {
        rewriteRun(
                //language=kotlin
                kotlin(
                        """
                                import org.springframework.security.config.annotation.web.builders.WebSecurity

                                class SecurityConfig {
                                    fun configure(web: WebSecurity?) {
                                        web?.ignoring()
                                            ?.antMatchers(
                                                "/v2/api-docs",
                                                "/swagger-ui/**")
                                    }
                                }
                                """,
                        """
                                import org.springframework.security.config.annotation.web.builders.WebSecurity

                                class SecurityConfig {
                                    fun configure(web: WebSecurity?) {
                                        web?.ignoring()
                                            ?.requestMatchers(
                                                "/v2/api-docs",
                                                "/swagger-ui/**")
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void kotlinLambdaDsl() {
        rewriteRun(
                //language=kotlin
                kotlin(
                        """
                                import org.springframework.http.HttpMethod
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                import org.springframework.security.web.SecurityFilterChain

                                class SecurityConfig {
                                    fun filterChain(http: HttpSecurity): SecurityFilterChain {
                                        http.csrf { csrf -> csrf.ignoringAntMatchers("/h2-console/**") }
                                            .authorizeHttpRequests { requests ->
                                                requests
                                                    .antMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                                                    .anyRequest().authenticated()
                                            }
                                        return http.build()
                                    }
                                }
                                """,
                        """
                                import org.springframework.http.HttpMethod
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                import org.springframework.security.web.SecurityFilterChain

                                class SecurityConfig {
                                    fun filterChain(http: HttpSecurity): SecurityFilterChain {
                                        http.csrf { csrf -> csrf.ignoringRequestMatchers("/h2-console/**") }
                                            .authorizeHttpRequests { requests ->
                                                requests
                                                    .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                                                    .anyRequest().authenticated()
                                            }
                                        return http.build()
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void kotlinNullSafeRegexMatchers() {
        rewriteRun(
                //language=kotlin
                kotlin(
                        """
                                import org.springframework.http.HttpMethod
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity

                                class SecurityConfig {
                                    fun configure(http: HttpSecurity?) {
                                        http?.authorizeRequests()?.regexMatchers("/api/.*")?.authenticated()
                                            ?.regexMatchers(HttpMethod.GET, "/admin/.*")?.hasRole("ADMIN")
                                    }
                                }
                                """,
                        """
                                import org.springframework.http.HttpMethod
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                import org.springframework.security.web.util.matcher.RegexRequestMatcher

                                class SecurityConfig {
                                    fun configure(http: HttpSecurity?) {
                                        http?.authorizeRequests()?.requestMatchers(RegexRequestMatcher("/api/.*", null))?.authenticated()
                                            ?.requestMatchers(RegexRequestMatcher("/admin/.*", HttpMethod.GET.toString()))?.hasRole("ADMIN")
                                    }
                                }
                                """
                )
        );
    }

    @Nested
    class Kotlin {

        @Test
        void antMatchersInTrailingLambda() {
            rewriteRun(
                    //language=kotlin
                    kotlin(
                            """
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity

                                    class SecurityConfig {
                                        fun configure(http: HttpSecurity) {
                                            http.authorizeHttpRequests { authz ->
                                                authz.antMatchers("/static/**", "/public/**").permitAll()
                                                    .mvcMatchers("/admin/**").hasRole("ADMIN")
                                                    .anyRequest().authenticated()
                                            }
                                        }
                                    }
                                    """,
                            """
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity

                                    class SecurityConfig {
                                        fun configure(http: HttpSecurity) {
                                            http.authorizeHttpRequests { authz ->
                                                authz.requestMatchers("/static/**", "/public/**").permitAll()
                                                    .requestMatchers("/admin/**").hasRole("ADMIN")
                                                    .anyRequest().authenticated()
                                            }
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void antMatchersWithHttpMethodInChain() {
            rewriteRun(
                    //language=kotlin
                    kotlin(
                            """
                                    import org.springframework.http.HttpMethod
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity

                                    class SecurityConfig {
                                        fun configure(http: HttpSecurity) {
                                            http.authorizeRequests()
                                                .antMatchers(HttpMethod.GET, "/actuator/**").permitAll()
                                                .anyRequest().authenticated()
                                        }
                                    }
                                    """,
                            """
                                    import org.springframework.http.HttpMethod
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity

                                    class SecurityConfig {
                                        fun configure(http: HttpSecurity) {
                                            http.authorizeRequests()
                                                .requestMatchers(HttpMethod.GET, "/actuator/**").permitAll()
                                                .anyRequest().authenticated()
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void regexMatchers() {
            rewriteRun(
                    //language=kotlin
                    kotlin(
                            """
                                    import org.springframework.http.HttpMethod
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity

                                    class SecurityConfig {
                                        fun configure(http: HttpSecurity) {
                                            http.authorizeHttpRequests { authz ->
                                                authz.regexMatchers("/static/.*").permitAll()
                                                    .regexMatchers(HttpMethod.GET, "/api/.*").authenticated()
                                            }
                                        }
                                    }
                                    """,
                            """
                                    import org.springframework.http.HttpMethod
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.web.util.matcher.RegexRequestMatcher

                                    class SecurityConfig {
                                        fun configure(http: HttpSecurity) {
                                            http.authorizeHttpRequests { authz ->
                                                authz.requestMatchers(RegexRequestMatcher("/static/.*", null)).permitAll()
                                                    .requestMatchers(RegexRequestMatcher("/api/.*", HttpMethod.GET.toString())).authenticated()
                                            }
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void csrfIgnoringAntMatchers() {
            rewriteRun(
                    //language=kotlin
                    kotlin(
                            """
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity

                                    class SecurityConfig {
                                        fun configure(http: HttpSecurity) {
                                            http.csrf { csrf -> csrf.ignoringAntMatchers("/api/**") }
                                        }
                                    }
                                    """,
                            """
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity

                                    class SecurityConfig {
                                        fun configure(http: HttpSecurity) {
                                            http.csrf { csrf -> csrf.ignoringRequestMatchers("/api/**") }
                                        }
                                    }
                                    """
                    )
            );
        }
    }
}
