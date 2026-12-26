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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openrewrite.DocumentExample;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.java.JavaParser;
import org.openrewrite.kotlin.KotlinParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;
import org.openrewrite.test.TypeValidation;

import static org.openrewrite.java.Assertions.java;
import static org.openrewrite.java.Assertions.mavenProject;
import static org.openrewrite.kotlin.Assertions.kotlin;

@SuppressWarnings({"RedundantThrows", "UnnecessaryLocalVariable"})
class WebSecurityConfigurerAdapterTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new WebSecurityConfigurerAdapter())
                .parser(JavaParser.fromJavaVersion()
                        //language=java
                        .dependsOn(
                                """
                                        package org.springframework.boot.autoconfigure.security.oauth2.client;
                                        public @interface EnableOAuth2Sso {}
                                        """,
                                """
                                        package org.springframework.security.oauth2.config.annotation.web.configuration;
                                        public @interface EnableAuthorizationServer {}
                                        """,
                                """
                                        package org.springframework.security.oauth2.config.annotation.web.configuration;
                                        public @interface EnableResourceServer {}
                                        """
                        )
                        .classpathFromResources(new InMemoryExecutionContext(),
                                "spring-boot-autoconfigure-2.7",
                                "spring-boot-2.7",
                                "spring-beans-4",
                                "spring-context-4",
                                "spring-web-4",
                                "spring-core-4",
                                "spring-security-core-5.7",
                                "spring-security-crypto-5.8",
                                "spring-security-config-5.7",
                                "spring-security-web-5.7",
                                "tomcat-embed"
                        ))
                .parser(KotlinParser.builder()
                        .classpathFromResources(new InMemoryExecutionContext(),
                                "spring-beans-4",
                                "spring-context-4",
                                "spring-web-4",
                                "spring-core-4",
                                "spring-security-core-5.7",
                                "spring-security-crypto-5.8",
                                "spring-security-config-5.7",
                                "spring-security-web-5.7",
                                "tomcat-embed"
                        ));
    }

    @DocumentExample
    @Test
    void configureHttpSecurityMethod() {
        //language=java
        rewriteRun(
                java(
                        """
                                package com.example.websecuritydemo;

                                import static org.springframework.security.config.Customizer.withDefaults;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;

                                @Configuration
                                public class SecurityConfiguration extends WebSecurityConfigurerAdapter {

                                    @Override
                                    protected void configure(HttpSecurity http) throws Exception {
                                        http
                                            .authorizeHttpRequests((authz) -> authz
                                                .anyRequest().authenticated()
                                            )
                                            .httpBasic(withDefaults());
                                    }

                                    void someMethod() {}

                                }
                                """,
                        """
                                package com.example.websecuritydemo;

                                import static org.springframework.security.config.Customizer.withDefaults;

                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.web.SecurityFilterChain;

                                @Configuration
                                public class SecurityConfiguration {

                                    @Bean
                                    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                                        http
                                            .authorizeHttpRequests((authz) -> authz
                                                .anyRequest().authenticated()
                                            )
                                            .httpBasic(withDefaults());
                                        return http.build();
                                    }

                                    void someMethod() {}

                                }
                                """
                )
        );
    }

    @Test
    void enableWebSecurityWithoutDirectConfiguration() {
        rewriteRun(
                java(
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.builders.WebSecurity;
                                import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;

                                @EnableWebSecurity
                                class SecurityConfig extends WebSecurityConfigurerAdapter {
                                    @Override
                                    protected void configure(HttpSecurity http) throws Exception {
                                        http.authorizeRequests().anyRequest().authenticated();
                                    }

                                    @Override
                                    public void configure(WebSecurity web) {
                                        web.ignoring().antMatchers("/static/**");
                                    }
                                }
                                """,
                        """
                                import org.springframework.context.annotation.Bean;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
                                import org.springframework.security.web.SecurityFilterChain;

                                @EnableWebSecurity
                                class SecurityConfig {
                                    @Bean
                                    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                                        http.authorizeRequests().anyRequest().authenticated();
                                        return http.build();
                                    }

                                    @Bean
                                    WebSecurityCustomizer webSecurityCustomizer() {
                                        return (web) -> {
                                            web.ignoring().antMatchers("/static/**");
                                        };
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void customConfigurationMetaAnnotation() {
        rewriteRun(
                java(
                        """
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;

                                @Configuration
                                @interface SecurityConfiguration {}

                                @SecurityConfiguration
                                class SecurityConfig extends WebSecurityConfigurerAdapter {
                                    @Override
                                    protected void configure(HttpSecurity http) throws Exception {
                                        http.authorizeRequests().anyRequest().authenticated();
                                    }
                                }
                                """,
                        """
                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.web.SecurityFilterChain;

                                @Configuration
                                @interface SecurityConfiguration {}

                                @SecurityConfiguration
                                class SecurityConfig {
                                    @Bean
                                    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                                        http.authorizeRequests().anyRequest().authenticated();
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void configureHttpSecurityMethodInlinesSuperCall() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;

                                @Configuration
                                class SecurityConfiguration extends WebSecurityConfigurerAdapter {
                                    @Override
                                    protected void configure(HttpSecurity http) throws Exception {
                                        super.configure(http);
                                        http.csrf().disable();
                                    }
                                }
                                """,
                        """
                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.web.SecurityFilterChain;

                                @Configuration
                                class SecurityConfiguration {
                                    @Bean
                                    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                                        http.authorizeRequests((requests) -> requests.anyRequest().authenticated());
                                        http.formLogin();
                                        http.httpBasic();
                                        http.csrf().disable();
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void noConfigurationAnnotation() {
        //language=java
        rewriteRun(
                java(
                        """
                                package com.example.websecuritydemo;

                                import static org.springframework.security.config.Customizer.withDefaults;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;

                                public class SecurityConfiguration extends WebSecurityConfigurerAdapter {

                                    @Override
                                    protected void configure(HttpSecurity http) throws Exception {
                                        http
                                            .authorizeHttpRequests((authz) -> authz
                                                .anyRequest().authenticated()
                                            )
                                            .httpBasic(withDefaults());
                                    }

                                }
                                """
                )
        );
    }

    @Test
    void configureWebSecurityMethod() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
                                import org.springframework.security.config.annotation.web.builders.WebSecurity;

                                @Configuration
                                public class SecurityConfiguration extends WebSecurityConfigurerAdapter {

                                    @Override
                                    public void configure(WebSecurity web) {
                                        web.ignoring().antMatchers("/ignore1", "/ignore2");
                                    }
                                }
                                """,
                        """
                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;

                                @Configuration
                                public class SecurityConfiguration {

                                    @Bean
                                    WebSecurityCustomizer webSecurityCustomizer() {
                                        return (web) -> {
                                            web.ignoring().antMatchers("/ignore1", "/ignore2");
                                        };
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void configureAuthManagerMethod() {
        //language=java
        rewriteRun(
                // The input's `new PersonContextMapper()` has no constructor type.
                spec -> spec.typeValidationOptions(TypeValidation.all().constructorInvocations(false)),
                java(
                        """
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
                                import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
                                import org.springframework.security.ldap.userdetails.PersonContextMapper;

                                @Configuration
                                public class SecurityConfiguration extends WebSecurityConfigurerAdapter {

                                    @Override
                                    protected void configure(AuthenticationManagerBuilder auth) {
                                        auth
                                            .ldapAuthentication()
                                            .userDetailsContextMapper(new PersonContextMapper())
                                            .userDnPatterns("uid={0},ou=people")
                                            .contextSource()
                                            .port(0);
                                    }
                                }
                                """,
                        """
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
                                import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
                                import org.springframework.security.ldap.userdetails.PersonContextMapper;

                                @Configuration
                                public class SecurityConfiguration extends WebSecurityConfigurerAdapter {

                                    /*~~(Migrate manually based on https://spring.io/blog/2022/02/21/spring-security-without-the-websecurityconfigureradapter)~~>*/@Override
                                    protected void configure(AuthenticationManagerBuilder auth) {
                                        auth
                                            .ldapAuthentication()
                                            .userDetailsContextMapper(new PersonContextMapper())
                                            .userDnPatterns("uid={0},ou=people")
                                            .contextSource()
                                            .port(0);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void overrideInapplicableMethod() {
        //language=java
        rewriteRun(
                java(
                        """
                                import static org.springframework.security.config.Customizer.withDefaults;

                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.authentication.AuthenticationManager;
                                import org.springframework.security.core.userdetails.UserDetailsService;

                                @Configuration
                                public class SecurityConfiguration extends WebSecurityConfigurerAdapter {

                                    @Override
                                    protected void configure(HttpSecurity http) throws Exception {
                                        http
                                            .authorizeHttpRequests((authz) -> authz
                                                .anyRequest().authenticated()
                                            )
                                            .httpBasic(withDefaults());
                                    }

                                    @Override
                                    public UserDetailsService userDetailsServiceBean() throws Exception  {
                                        return null;
                                    }

                                    @Override
                                    public AuthenticationManager authenticationManagerBean() throws Exception {
                                        return null;
                                    }
                                }
                                """,
                        """
                                import static org.springframework.security.config.Customizer.withDefaults;

                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.authentication.AuthenticationManager;
                                import org.springframework.security.core.userdetails.UserDetailsService;

                                @Configuration
                                public class SecurityConfiguration extends WebSecurityConfigurerAdapter {

                                    @Override
                                    protected void configure(HttpSecurity http) throws Exception {
                                        http
                                            .authorizeHttpRequests((authz) -> authz
                                                .anyRequest().authenticated()
                                            )
                                            .httpBasic(withDefaults());
                                    }

                                    /*~~(Migrate manually based on https://spring.io/blog/2022/02/21/spring-security-without-the-websecurityconfigureradapter)~~>*/@Override
                                    public UserDetailsService userDetailsServiceBean() throws Exception  {
                                        return null;
                                    }

                                    /*~~(Migrate manually based on https://spring.io/blog/2022/02/21/spring-security-without-the-websecurityconfigureradapter)~~>*/@Override
                                    public AuthenticationManager authenticationManagerBean() throws Exception {
                                        return null;
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void inapplicableMethodInvocation() {
        //language=java
        rewriteRun(
                java(
                        """
                                import static org.springframework.security.config.Customizer.withDefaults;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;

                                @Configuration
                                public class SecurityConfiguration extends WebSecurityConfigurerAdapter {

                                    @Override
                                    protected void configure(HttpSecurity http) {
                                        System.out.println(getApplicationContext());
                                        http
                                            .authorizeHttpRequests((authz) -> authz
                                                .anyRequest().authenticated()
                                            )
                                            .httpBasic(withDefaults());
                                    }

                                    public void someMethod() {}
                                }
                                """,
                        """
                                import static org.springframework.security.config.Customizer.withDefaults;

                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.web.SecurityFilterChain;

                                @Configuration
                                public class SecurityConfiguration {

                                    @Bean
                                    SecurityFilterChain filterChain(HttpSecurity http) {
                                        System.out.println(getApplicationContext());
                                        http
                                            .authorizeHttpRequests((authz) -> authz
                                                .anyRequest().authenticated()
                                            )
                                            .httpBasic(withDefaults());
                                        return http.build();
                                    }

                                    public void someMethod() {}
                                }
                                """
                )
        );
    }

    @Test
    void configureHttpSecurityMethodWithNotApplicableMethodInNonStaticInnerClass() {
        //language=java
        rewriteRun(
                java(
                        """
                                import static org.springframework.security.config.Customizer.withDefaults;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;

                                @Configuration
                                public class SecurityConfiguration extends WebSecurityConfigurerAdapter {

                                    @Override
                                    protected void configure(HttpSecurity http) throws Exception {
                                        http
                                            .authorizeHttpRequests((authz) -> authz
                                                .anyRequest().authenticated()
                                            )
                                            .httpBasic(withDefaults());
                                    }

                                    @Configuration
                                    public class InnerSecurityConfiguration {
                                        protected void configure() throws Exception {
                                            System.out.println(getApplicationContext());
                                        }
                                    }
                                }
                                """,
                        """
                                import static org.springframework.security.config.Customizer.withDefaults;

                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.web.SecurityFilterChain;

                                @Configuration
                                public class SecurityConfiguration {

                                    @Bean
                                    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                                        http
                                            .authorizeHttpRequests((authz) -> authz
                                                .anyRequest().authenticated()
                                            )
                                            .httpBasic(withDefaults());
                                        return http.build();
                                    }

                                    @Configuration
                                    public class InnerSecurityConfiguration {
                                        protected void configure() throws Exception {
                                            System.out.println(getApplicationContext());
                                        }
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void multipleClasses() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.springframework.context.annotation.Bean;
                                import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.core.annotation.Order;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
                                import org.springframework.security.core.userdetails.UserDetailsService;
                                import org.springframework.security.provisioning.InMemoryUserDetailsManager;

                                @EnableWebSecurity
                                public class MultiHttpSecurityConfig {
                                    @Bean
                                    public UserDetailsService userDetailsService() throws Exception {
                                        InMemoryUserDetailsManager manager = new InMemoryUserDetailsManager();
                                        return manager;
                                    }

                                    @Configuration
                                    @Order(1)
                                    public static class ApiWebSecurityConfigurationAdapter extends WebSecurityConfigurerAdapter {
                                        protected void configure(HttpSecurity http) throws Exception {
                                            http
                                                .antMatcher("/api/**")
                                                .authorizeRequests()
                                                    .anyRequest().hasRole("ADMIN")
                                                    .and()
                                                .httpBasic();
                                        }
                                    }

                                    @Configuration
                                    @ConditionalOnProperty(prefix = "x.y", value = "enabled", havingValue = "true", matchIfMissing = true)
                                    public static class FormLoginWebSecurityConfigurerAdapter extends WebSecurityConfigurerAdapter {

                                        @Override
                                        protected void configure(HttpSecurity http) throws Exception {
                                            http
                                                .authorizeRequests()
                                                    .anyRequest().authenticated()
                                                    .and()
                                                .formLogin();
                                        }
                                    }
                                }
                                """,
                        """
                                import org.springframework.context.annotation.Bean;
                                import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
                                import org.springframework.core.annotation.Order;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
                                import org.springframework.security.core.userdetails.UserDetailsService;
                                import org.springframework.security.provisioning.InMemoryUserDetailsManager;
                                import org.springframework.security.web.SecurityFilterChain;

                                @EnableWebSecurity
                                public class MultiHttpSecurityConfig {
                                    @Bean
                                    public UserDetailsService userDetailsService() throws Exception {
                                        InMemoryUserDetailsManager manager = new InMemoryUserDetailsManager();
                                        return manager;
                                    }

                                    @Bean
                                    @Order(1)
                                    SecurityFilterChain apiWebSecurityConfigurationSecurityFilterChain(HttpSecurity http) throws Exception {
                                        http
                                                .antMatcher("/api/**")
                                                .authorizeRequests()
                                                .anyRequest().hasRole("ADMIN")
                                                .and()
                                                .httpBasic();
                                        return http.build();
                                    }

                                    @Bean
                                    @ConditionalOnProperty(prefix = "x.y", value = "enabled", havingValue = "true", matchIfMissing = true)
                                    SecurityFilterChain formLoginSecurityFilterChain(HttpSecurity http) throws Exception {
                                        http
                                                .authorizeRequests()
                                                .anyRequest().authenticated()
                                                .and()
                                                .formLogin();
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void multipleClassesNoFlattening() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.springframework.context.annotation.Bean;
                                import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.core.annotation.Order;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
                                import org.springframework.security.core.userdetails.UserDetailsService;
                                import org.springframework.security.provisioning.InMemoryUserDetailsManager;

                                @EnableWebSecurity
                                public class MultiHttpSecurityConfig {
                                    private int a;

                                    @Bean
                                    public UserDetailsService userDetailsService() throws Exception {
                                        InMemoryUserDetailsManager manager = new InMemoryUserDetailsManager();
                                        return manager;
                                    }

                                    @Configuration
                                    @Order(1)
                                    @ConditionalOnProperty(prefix = "x.y", value = "enabled", havingValue = "true", matchIfMissing = true)
                                    public static class ApiWebSecurityConfigurationAdapter extends WebSecurityConfigurerAdapter {
                                        private String a;
                                        protected void configure(HttpSecurity http) throws Exception {
                                            http
                                                .antMatcher("/api/**")
                                                .authorizeRequests()
                                                    .anyRequest().hasRole("ADMIN")
                                                    .and()
                                                .httpBasic();
                                        }
                                    }

                                    @Configuration
                                    public static class FormLoginWebSecurityConfigurerAdapter extends WebSecurityConfigurerAdapter {

                                        @Override
                                        protected void configure(HttpSecurity http) throws Exception {
                                            http
                                                .authorizeRequests()
                                                    .anyRequest().authenticated()
                                                    .and()
                                                .formLogin();
                                        }
                                    }
                                }
                                """,
                        """
                                import org.springframework.context.annotation.Bean;
                                import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.core.annotation.Order;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
                                import org.springframework.security.core.userdetails.UserDetailsService;
                                import org.springframework.security.provisioning.InMemoryUserDetailsManager;
                                import org.springframework.security.web.SecurityFilterChain;

                                @EnableWebSecurity
                                public class MultiHttpSecurityConfig {
                                    private int a;

                                    @Bean
                                    public UserDetailsService userDetailsService() throws Exception {
                                        InMemoryUserDetailsManager manager = new InMemoryUserDetailsManager();
                                        return manager;
                                    }

                                    @Configuration
                                    @Order(1)
                                    @ConditionalOnProperty(prefix = "x.y", value = "enabled", havingValue = "true", matchIfMissing = true)
                                    public static class ApiWebSecurityConfigurationAdapter {
                                        private String a;

                                        @Bean
                                        SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                                            http
                                                .antMatcher("/api/**")
                                                .authorizeRequests()
                                                    .anyRequest().hasRole("ADMIN")
                                                    .and()
                                                .httpBasic();
                                            return http.build();
                                        }
                                    }

                                    @Bean
                                    SecurityFilterChain formLoginSecurityFilterChain(HttpSecurity http) throws Exception {
                                        http
                                                .authorizeRequests()
                                                .anyRequest().authenticated()
                                                .and()
                                                .formLogin();
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void inMemoryConfig() {
        rewriteRun(
                //language=java
                java(
                        """
                                package com.example.websecuritydemo;

                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
                                import org.springframework.security.core.userdetails.User;
                                import org.springframework.security.core.userdetails.UserDetails;

                                @Configuration
                                public class SecurityConfiguration extends WebSecurityConfigurerAdapter {
                                    @Override
                                    protected void configure(AuthenticationManagerBuilder auth) throws Exception {
                                        UserDetails user = User.withDefaultPasswordEncoder().username("user").password("password").roles("USER")
                                            .build();
                                        auth.inMemoryAuthentication().withUser(user);
                                    }
                                }
                                """,
                        """
                                package com.example.websecuritydemo;

                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.core.userdetails.User;
                                import org.springframework.security.core.userdetails.UserDetails;
                                import org.springframework.security.provisioning.InMemoryUserDetailsManager;

                                @Configuration
                                public class SecurityConfiguration {
                                    @Bean
                                    InMemoryUserDetailsManager inMemoryAuthManager() throws Exception {
                                        UserDetails user = User.withDefaultPasswordEncoder().username("user").password("password").roles("USER")
                                            .build();
                                        return new InMemoryUserDetailsManager(user);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void inMemoryConfigWithUserBuilder() {
        rewriteRun(
                //language=java
                java(
                        """
                                package com.example.websecuritydemo;

                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
                                import org.springframework.security.core.userdetails.User;
                                import org.springframework.security.core.userdetails.User.UserBuilder;

                                @Configuration
                                public class SecurityConfiguration extends WebSecurityConfigurerAdapter {
                                    @Override
                                    protected void configure(AuthenticationManagerBuilder auth) throws Exception {
                                        UserBuilder builder = User.withDefaultPasswordEncoder().username("user").password("password").roles("USER");
                                        auth.inMemoryAuthentication().withUser(builder);
                                    }
                                }
                                """,
                        """
                                package com.example.websecuritydemo;

                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.core.userdetails.User;
                                import org.springframework.security.core.userdetails.User.UserBuilder;
                                import org.springframework.security.provisioning.InMemoryUserDetailsManager;

                                @Configuration
                                public class SecurityConfiguration {
                                    @Bean
                                    InMemoryUserDetailsManager inMemoryAuthManager() throws Exception {
                                        UserBuilder builder = User.withDefaultPasswordEncoder().username("user").password("password").roles("USER");
                                        return new InMemoryUserDetailsManager(builder.build());
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void inMemoryConfigWithUserString() {
        rewriteRun(
                //language=java
                java(
                        """
                                package com.example.websecuritydemo;

                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;

                                @Configuration
                                public class SecurityConfiguration extends WebSecurityConfigurerAdapter {
                                    @Override
                                      protected void configure(AuthenticationManagerBuilder auth) throws Exception {
                                          auth.inMemoryAuthentication().withUser("user").password("{noop}password").roles("USER");
                                    }
                                }
                                """,
                        """
                                package com.example.websecuritydemo;

                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.core.userdetails.User;
                                import org.springframework.security.provisioning.InMemoryUserDetailsManager;

                                @Configuration
                                public class SecurityConfiguration {
                                    @Bean
                                    InMemoryUserDetailsManager inMemoryAuthManager() throws Exception {
                                        return new InMemoryUserDetailsManager(User.withUsername("user").password("{noop}password").roles("USER").build());
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void inMemoryConfigWithMultipleUsers() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;

                                @Configuration
                                class SecurityConfiguration extends WebSecurityConfigurerAdapter {
                                    @Override
                                    protected void configure(AuthenticationManagerBuilder auth) throws Exception {
                                        auth.inMemoryAuthentication()
                                            .withUser("user").password("{noop}user").roles("USER")
                                            .and()
                                            .withUser("admin").password("{noop}admin").roles("USER", "ADMIN");
                                    }
                                }
                                """,
                        """
                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.core.userdetails.User;
                                import org.springframework.security.provisioning.InMemoryUserDetailsManager;

                                @Configuration
                                class SecurityConfiguration {
                                    @Bean
                                    InMemoryUserDetailsManager inMemoryAuthManager() throws Exception {
                                        return new InMemoryUserDetailsManager(
                                                User.withUsername("user").password("{noop}user").roles("USER").build(),
                                                User.withUsername("admin").password("{noop}admin").roles("USER", "ADMIN").build());
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void inMemoryConfigWithUserSubtype() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
                                import org.springframework.security.core.userdetails.User;

                                import static java.util.Collections.emptyList;

                                @Configuration
                                class SecurityConfiguration extends WebSecurityConfigurerAdapter {
                                    @Override
                                    protected void configure(AuthenticationManagerBuilder auth) throws Exception {
                                        User user = new User("user", "{noop}password", emptyList());
                                        auth.inMemoryAuthentication().withUser(user);
                                    }
                                }
                                """,
                        """
                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.core.userdetails.User;
                                import org.springframework.security.provisioning.InMemoryUserDetailsManager;

                                import static java.util.Collections.emptyList;

                                @Configuration
                                class SecurityConfiguration {
                                    @Bean
                                    InMemoryUserDetailsManager inMemoryAuthManager() throws Exception {
                                        User user = new User("user", "{noop}password", emptyList());
                                        return new InMemoryUserDetailsManager(user);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void inMemoryConfigWithPasswordEncoderIsMarked() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
                                import org.springframework.security.crypto.password.NoOpPasswordEncoder;

                                @Configuration
                                class SecurityConfiguration extends WebSecurityConfigurerAdapter {
                                    @Override
                                    protected void configure(AuthenticationManagerBuilder auth) throws Exception {
                                        auth.inMemoryAuthentication()
                                            .passwordEncoder(NoOpPasswordEncoder.getInstance())
                                            .withUser("user").password("password").roles("USER");
                                    }
                                }
                                """,
                        """
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
                                import org.springframework.security.crypto.password.NoOpPasswordEncoder;

                                @Configuration
                                class SecurityConfiguration extends WebSecurityConfigurerAdapter {
                                    /*~~(Migrate manually based on https://spring.io/blog/2022/02/21/spring-security-without-the-websecurityconfigureradapter)~~>*/@Override
                                    protected void configure(AuthenticationManagerBuilder auth) throws Exception {
                                        auth.inMemoryAuthentication()
                                            .passwordEncoder(NoOpPasswordEncoder.getInstance())
                                            .withUser("user").password("password").roles("USER");
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void inMemoryConfigWithUsersInSeparateStatementsIsMarked() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;

                                @Configuration
                                class SecurityConfiguration extends WebSecurityConfigurerAdapter {
                                    @Override
                                    protected void configure(AuthenticationManagerBuilder auth) throws Exception {
                                        auth.inMemoryAuthentication().withUser("user").password("{noop}user").roles("USER");
                                        auth.inMemoryAuthentication().withUser("admin").password("{noop}admin").roles("ADMIN");
                                    }
                                }
                                """,
                        """
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;

                                @Configuration
                                class SecurityConfiguration extends WebSecurityConfigurerAdapter {
                                    /*~~(Migrate manually based on https://spring.io/blog/2022/02/21/spring-security-without-the-websecurityconfigureradapter)~~>*/@Override
                                    protected void configure(AuthenticationManagerBuilder auth) throws Exception {
                                        auth.inMemoryAuthentication().withUser("user").password("{noop}user").roles("USER");
                                        auth.inMemoryAuthentication().withUser("admin").password("{noop}admin").roles("ADMIN");
                                    }
                                }
                                """
                )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "org.springframework.boot.autoconfigure.security.oauth2.client.EnableOAuth2Sso",
            "org.springframework.security.oauth2.config.annotation.web.configuration.EnableAuthorizationServer"
    })
    void legacyOAuth2InAnotherModuleIsMarked(String annotation) {
        rewriteRun(
                mavenProject("legacy-oauth2",
                        //language=java
                        java(
                                """
                                        import org.springframework.context.annotation.Configuration;

                                        @%s
                                        @Configuration
                                        public class LegacyOAuth2Configuration {
                                        }
                                        """.formatted(annotation)
                        )
                ),
                mavenProject("web",
                        //language=java
                        java(
                                """
                                        import org.springframework.context.annotation.Configuration;
                                        import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                        import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;

                                        @Configuration
                                        public class SecurityConfiguration extends WebSecurityConfigurerAdapter {

                                            @Override
                                            protected void configure(HttpSecurity http) throws Exception {
                                                http.authorizeRequests().anyRequest().authenticated();
                                            }
                                        }
                                        """,
                                """
                                        import org.springframework.context.annotation.Configuration;
                                        import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                        import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;

                                        /*~~(Migrate off the end-of-life spring-security-oauth2 project first: it registers a WebSecurityConfigurerAdapter of its own, which cannot be combined with a SecurityFilterChain bean)~~>*/@Configuration
                                        public class SecurityConfiguration extends WebSecurityConfigurerAdapter {

                                            @Override
                                            protected void configure(HttpSecurity http) throws Exception {
                                                http.authorizeRequests().anyRequest().authenticated();
                                            }
                                        }
                                        """
                        )
                )
        );
    }

    @Test
    void resourceServerDoesNotStopMigration() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.oauth2.config.annotation.web.configuration.EnableResourceServer;

                                @EnableResourceServer
                                @Configuration
                                public class ResourceServerConfiguration {
                                }
                                """
                ),
                //language=java
                java(
                        """
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;

                                @Configuration
                                public class SecurityConfiguration extends WebSecurityConfigurerAdapter {

                                    @Override
                                    protected void configure(HttpSecurity http) throws Exception {
                                        http.authorizeRequests().anyRequest().authenticated();
                                    }
                                }
                                """,
                        """
                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.web.SecurityFilterChain;

                                @Configuration
                                public class SecurityConfiguration {

                                    @Bean
                                    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                                        http.authorizeRequests().anyRequest().authenticated();
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void otherAdapterOverrideLosesOverrideAnnotation() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
                                import org.springframework.security.core.userdetails.UserDetailsService;

                                @Configuration
                                class SecurityConfiguration extends WebSecurityConfigurerAdapter {
                                    private final UserDetailsService users;

                                    SecurityConfiguration(UserDetailsService users) {
                                        this.users = users;
                                    }

                                    @Override
                                    protected void configure(HttpSecurity http) throws Exception {
                                        http.httpBasic();
                                    }

                                    @Override
                                    protected UserDetailsService userDetailsService() {
                                        return users;
                                    }

                                    @Override
                                    public String toString() {
                                        return "security";
                                    }
                                }
                                """,
                        """
                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.core.userdetails.UserDetailsService;
                                import org.springframework.security.web.SecurityFilterChain;

                                @Configuration
                                class SecurityConfiguration {
                                    private final UserDetailsService users;

                                    SecurityConfiguration(UserDetailsService users) {
                                        this.users = users;
                                    }

                                    @Bean
                                    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                                        http.httpBasic();
                                        return http.build();
                                    }

                                    protected UserDetailsService userDetailsService() {
                                        return users;
                                    }

                                    @Override
                                    public String toString() {
                                        return "security";
                                    }
                                }
                                """
                )
        );
    }

    @Nested
    class Kotlin {

        @Test
        void configureHttpSecurityMethod() {
            rewriteRun(
                    //language=kotlin
                    kotlin(
                            """
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter

                                    @Configuration
                                    class SecurityConfiguration : WebSecurityConfigurerAdapter() {

                                        @Throws(Exception::class)
                                        override fun configure(http: HttpSecurity) {
                                            http
                                                .csrf().disable()
                                                .authorizeRequests()
                                                .anyRequest().authenticated()
                                                .and().httpBasic()
                                        }
                                    }
                                    """,
                            """
                                    import org.springframework.context.annotation.Bean
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.web.SecurityFilterChain

                                    @Configuration
                                    class SecurityConfiguration {

                                        @Bean
                                        @Throws(Exception::class)
                                        fun filterChain(http: HttpSecurity): SecurityFilterChain {
                                            http
                                                .csrf().disable()
                                                .authorizeRequests()
                                                .anyRequest().authenticated()
                                                .and().httpBasic()
                                            return http.build()
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void emptyProtectedConfigure() {
            rewriteRun(
                    //language=kotlin
                    kotlin(
                            """
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter

                                    @Configuration
                                    class SecurityConfiguration : WebSecurityConfigurerAdapter() {
                                        protected override fun configure(http: HttpSecurity) {
                                        }
                                    }
                                    """,
                            """
                                    import org.springframework.context.annotation.Bean
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.web.SecurityFilterChain

                                    @Configuration
                                    class SecurityConfiguration {
                                        @Bean
                                        fun filterChain(http: HttpSecurity): SecurityFilterChain {
                                            return http.build()
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void nullableHttpSecurityParameter() {
            rewriteRun(
                    //language=kotlin
                    kotlin(
                            """
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter

                                    @Configuration
                                    class SecurityConfiguration : WebSecurityConfigurerAdapter() {
                                        override fun configure(http: HttpSecurity?) {
                                            http?.authorizeRequests()
                                                ?.anyRequest()
                                                ?.authenticated()
                                        }
                                    }
                                    """,
                            """
                                    import org.springframework.context.annotation.Bean
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.web.SecurityFilterChain

                                    @Configuration
                                    class SecurityConfiguration {
                                        @Bean
                                        fun filterChain(http: HttpSecurity): SecurityFilterChain {
                                            http?.authorizeRequests()
                                                ?.anyRequest()
                                                ?.authenticated()
                                            return http.build()
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void keepsOtherSupertypes() {
            rewriteRun(
                    //language=kotlin
                    kotlin(
                            """
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter

                                    interface Marker

                                    @Configuration
                                    class SecurityConfiguration : WebSecurityConfigurerAdapter(), Marker {
                                        override fun configure(http: HttpSecurity) {
                                            http.httpBasic()
                                        }
                                    }
                                    """,
                            """
                                    import org.springframework.context.annotation.Bean
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.web.SecurityFilterChain

                                    interface Marker

                                    @Configuration
                                    class SecurityConfiguration : Marker {
                                        @Bean
                                        fun filterChain(http: HttpSecurity): SecurityFilterChain {
                                            http.httpBasic()
                                            return http.build()
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void openClassKeepsBeanMethodsOpen() {
            rewriteRun(
                    //language=kotlin
                    kotlin(
                            """
                                    import org.springframework.context.annotation.Bean
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter
                                    import org.springframework.security.core.userdetails.UserDetailsService
                                    import org.springframework.security.provisioning.InMemoryUserDetailsManager

                                    @Configuration
                                    open class SecurityConfiguration : WebSecurityConfigurerAdapter() {

                                      override fun configure(http: HttpSecurity) {
                                        http.csrf().disable().authorizeRequests().anyRequest().authenticated().and().httpBasic()
                                      }

                                      @Bean
                                      override fun userDetailsService(): UserDetailsService {
                                        return InMemoryUserDetailsManager()
                                      }
                                    }
                                    """,
                            """
                                    import org.springframework.context.annotation.Bean
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.core.userdetails.UserDetailsService
                                    import org.springframework.security.provisioning.InMemoryUserDetailsManager
                                    import org.springframework.security.web.SecurityFilterChain

                                    @Configuration
                                    open class SecurityConfiguration {

                                      @Bean
                                      open fun filterChain(http: HttpSecurity): SecurityFilterChain {
                                        http.csrf().disable().authorizeRequests().anyRequest().authenticated().and().httpBasic()
                                        return http.build()
                                      }

                                      @Bean
                                      open fun userDetailsService(): UserDetailsService {
                                        return InMemoryUserDetailsManager()
                                      }
                                    }
                                    """
                    )
            );
        }

        @Test
        void otherAdapterOverrideLosesOverride() {
            rewriteRun(
                    //language=kotlin
                    kotlin(
                            """
                                    import org.springframework.beans.factory.annotation.Autowired
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter
                                    import org.springframework.security.core.userdetails.UserDetailsService

                                    @Configuration
                                    class WebSecurityConfig : WebSecurityConfigurerAdapter() {

                                        @Autowired
                                        lateinit var userDetailsService: UserDetailsService

                                        override fun configure(http: HttpSecurity) {
                                            http.httpBasic()
                                        }

                                        override fun userDetailsService() = userDetailsService
                                    }
                                    """,
                            """
                                    import org.springframework.beans.factory.annotation.Autowired
                                    import org.springframework.context.annotation.Bean
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.core.userdetails.UserDetailsService
                                    import org.springframework.security.web.SecurityFilterChain

                                    @Configuration
                                    class WebSecurityConfig {

                                        @Autowired
                                        lateinit var userDetailsService: UserDetailsService

                                        @Bean
                                        fun filterChain(http: HttpSecurity): SecurityFilterChain {
                                            http.httpBasic()
                                            return http.build()
                                        }

                                        fun userDetailsService() = userDetailsService
                                    }
                                    """
                    )
            );
        }

        @Test
        void expressionBodiedConfigure() {
            rewriteRun(
                    //language=kotlin
                    kotlin(
                            """
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter

                                    @Configuration
                                    class SecurityConfiguration : WebSecurityConfigurerAdapter() {
                                        override fun configure(http: HttpSecurity) = http.httpBasic().let { }
                                    }
                                    """,
                            """
                                    import org.springframework.context.annotation.Bean
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.web.SecurityFilterChain

                                    @Configuration
                                    class SecurityConfiguration {
                                        @Bean
                                        fun filterChain(http: HttpSecurity): SecurityFilterChain {
                                            http.httpBasic().let { }
                                            return http.build()
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void multilineExpressionBodiedConfigure() {
            rewriteRun(
                    //language=kotlin
                    kotlin(
                            """
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter

                                    @Configuration
                                    class SecurityConfiguration : WebSecurityConfigurerAdapter() {
                                        override fun configure(http: HttpSecurity) = http
                                            .httpBasic()
                                            .and()
                                            .csrf().disable().let { }
                                    }
                                    """,
                            """
                                    import org.springframework.context.annotation.Bean
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.web.SecurityFilterChain

                                    @Configuration
                                    class SecurityConfiguration {
                                        @Bean
                                        fun filterChain(http: HttpSecurity): SecurityFilterChain {
                                            http
                                                .httpBasic()
                                                .and()
                                                .csrf().disable().let { }
                                            return http.build()
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void configureHttpSecurityMethodInlinesSuperCall() {
            rewriteRun(
                    //language=kotlin
                    kotlin(
                            """
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter

                                    @Configuration
                                    class SecurityConfiguration : WebSecurityConfigurerAdapter() {
                                        override fun configure(http: HttpSecurity) {
                                            super.configure(http)
                                            http.csrf().disable()
                                        }
                                    }
                                    """,
                            """
                                    import org.springframework.context.annotation.Bean
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.web.SecurityFilterChain

                                    @Configuration
                                    class SecurityConfiguration {
                                        @Bean
                                        fun filterChain(http: HttpSecurity): SecurityFilterChain {
                                            http.authorizeRequests { requests -> requests.anyRequest().authenticated() }
                                            http.formLogin()
                                            http.httpBasic()
                                            http.csrf().disable()
                                            return http.build()
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void configureWebSecurityMethod() {
            rewriteRun(
                    //language=kotlin
                    kotlin(
                            """
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.config.annotation.web.builders.WebSecurity
                                    import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter

                                    @Configuration
                                    class SecurityConfiguration : WebSecurityConfigurerAdapter() {
                                        override fun configure(http: HttpSecurity) {
                                            http.authorizeRequests().anyRequest().authenticated()
                                        }

                                        override fun configure(web: WebSecurity) {
                                            web.ignoring().antMatchers("/ignore1", "/ignore2")
                                        }
                                    }
                                    """,
                            """
                                    import org.springframework.context.annotation.Bean
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer
                                    import org.springframework.security.web.SecurityFilterChain

                                    @Configuration
                                    class SecurityConfiguration {
                                        @Bean
                                        fun filterChain(http: HttpSecurity): SecurityFilterChain {
                                            http.authorizeRequests().anyRequest().authenticated()
                                            return http.build()
                                        }

                                        @Bean
                                        fun webSecurityCustomizer(): WebSecurityCustomizer {
                                            return WebSecurityCustomizer { web ->
                                                web.ignoring().antMatchers("/ignore1", "/ignore2")
                                            }
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void inMemoryConfigWithMultipleUsers() {
            rewriteRun(
                    //language=kotlin
                    kotlin(
                            """
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder
                                    import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter

                                    @Configuration
                                    class SecurityConfiguration : WebSecurityConfigurerAdapter() {
                                        override fun configure(auth: AuthenticationManagerBuilder) {
                                            auth.inMemoryAuthentication()
                                                .withUser("user").password("{noop}user").roles("USER")
                                                .and()
                                                .withUser("admin").password("{noop}admin").roles("USER", "ADMIN")
                                        }
                                    }
                                    """,
                            """
                                    import org.springframework.context.annotation.Bean
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.core.userdetails.User
                                    import org.springframework.security.provisioning.InMemoryUserDetailsManager

                                    @Configuration
                                    class SecurityConfiguration {
                                        @Bean
                                        fun inMemoryAuthManager(): InMemoryUserDetailsManager {
                                            return InMemoryUserDetailsManager(
                                                User.withUsername("user").password("{noop}user").roles("USER").build(),
                                                User.withUsername("admin").password("{noop}admin").roles("USER", "ADMIN").build())
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void inMemoryConfigWithUserDetails() {
            rewriteRun(
                    //language=kotlin
                    kotlin(
                            """
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder
                                    import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter
                                    import org.springframework.security.core.userdetails.User

                                    @Configuration
                                    class SecurityConfiguration : WebSecurityConfigurerAdapter() {
                                        @Throws(Exception::class)
                                        override fun configure(auth: AuthenticationManagerBuilder) {
                                            val user = User.withDefaultPasswordEncoder().username("user").password("password").roles("USER").build()
                                            auth.inMemoryAuthentication().withUser(user)
                                        }
                                    }
                                    """,
                            """
                                    import org.springframework.context.annotation.Bean
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.core.userdetails.User
                                    import org.springframework.security.provisioning.InMemoryUserDetailsManager

                                    @Configuration
                                    class SecurityConfiguration {
                                        @Bean
                                        @Throws(Exception::class)
                                        fun inMemoryAuthManager(): InMemoryUserDetailsManager {
                                            val user = User.withDefaultPasswordEncoder().username("user").password("password").roles("USER").build()
                                            return InMemoryUserDetailsManager(user)
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void conflictingMethodIsMarkedAndClassKept() {
            rewriteRun(
                    //language=kotlin
                    kotlin(
                            """
                                    import org.springframework.context.annotation.Bean
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.authentication.AuthenticationManager
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter

                                    @Configuration
                                    class SecurityConfiguration : WebSecurityConfigurerAdapter() {
                                        override fun configure(http: HttpSecurity) {
                                            http.httpBasic()
                                        }

                                        @Bean
                                        override fun authenticationManagerBean(): AuthenticationManager {
                                            return super.authenticationManagerBean()
                                        }
                                    }
                                    """,
                            """
                                    import org.springframework.context.annotation.Bean
                                    import org.springframework.context.annotation.Configuration
                                    import org.springframework.security.authentication.AuthenticationManager
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter

                                    @Configuration
                                    class SecurityConfiguration : WebSecurityConfigurerAdapter() {
                                        override fun configure(http: HttpSecurity) {
                                            http.httpBasic()
                                        }

                                        /*~~(Migrate manually based on https://spring.io/blog/2022/02/21/spring-security-without-the-websecurityconfigureradapter)~~>*/@Bean
                                        override fun authenticationManagerBean(): AuthenticationManager {
                                            return super.authenticationManagerBean()
                                        }
                                    }
                                    """
                    )
            );
        }
    }
}
