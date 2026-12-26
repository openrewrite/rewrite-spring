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

import static org.openrewrite.java.Assertions.java;
import static org.openrewrite.kotlin.Assertions.kotlin;

class AuthorizeHttpRequestsTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new AuthorizeHttpRequests())
                .parser(JavaParser.fromJavaVersion()
                        .classpathFromResources(new InMemoryExecutionContext(),
                                "spring-boot-2.7",
                                "spring-beans-4",
                                "spring-context-4",
                                "spring-web-4",
                                "spring-core-4",
                                "spring-security-core-5.7",
                                "spring-security-config-5.7",
                                "spring-security-web-5.7",
                                "tomcat-embed"))
                .parser(KotlinParser.builder()
                        .classpathFromResources(new InMemoryExecutionContext(),
                                "spring-beans-4",
                                "spring-context-4",
                                "spring-web-4",
                                "spring-core-4",
                                "spring-security-core-5.7",
                                "spring-security-config-5.7",
                                "spring-security-web-5.7",
                                "tomcat-embed"));
    }

    @DocumentExample
    @Test
    void noArgAuthorizeRequests() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;

                                @EnableWebSecurity
                                public class SecurityConfig extends WebSecurityConfigurerAdapter {

                                    @Override
                                    protected void configure(HttpSecurity http) throws Exception {
                                        http
                                            .authorizeRequests()
                                                .antMatchers("/blog/**").permitAll()
                                                .anyRequest().authenticated()
                                                .and()
                                            .formLogin()
                                                .loginPage("/login")
                                                .permitAll()
                                                .and()
                                            .rememberMe();
                                    }
                                }
                                """,
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;

                                @EnableWebSecurity
                                public class SecurityConfig extends WebSecurityConfigurerAdapter {

                                    @Override
                                    protected void configure(HttpSecurity http) throws Exception {
                                        http
                                            .authorizeHttpRequests()
                                                .antMatchers("/blog/**").permitAll()
                                                .anyRequest().authenticated()
                                                .and()
                                            .formLogin()
                                                .loginPage("/login")
                                                .permitAll()
                                                .and()
                                            .rememberMe();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void noArgAuthorizeRequestsOnSpringSecurity51() {
        rewriteRun(
                spec -> spec.parser(JavaParser.fromJavaVersion()
                        .classpathFromResources(new InMemoryExecutionContext(),
                                "spring-beans-4",
                                "spring-context-4",
                                "spring-web-4",
                                "spring-core-4",
                                "spring-security-core-5.1",
                                "spring-security-config-5.1",
                                "spring-security-web-5.1")),
                java(
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;

                                class Config {
                                    void configure(HttpSecurity http) throws Exception {
                                        http.authorizeRequests().anyRequest().authenticated();
                                    }
                                }
                                """,
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;

                                class Config {
                                    void configure(HttpSecurity http) throws Exception {
                                        http.authorizeHttpRequests().anyRequest().authenticated();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void customizerWhenOriginalApiDoesNotDeclareReplacement() {
        rewriteRun(
                spec -> spec.parser(JavaParser.fromJavaVersion().dependsOn(
                        """
                                package org.springframework.security.config;
                                public interface Customizer<T> { void customize(T target); }
                                """,
                        """
                                package org.springframework.security.config.annotation.web.configurers;
                                public class ExpressionUrlAuthorizationConfigurer<H> {
                                    public class ExpressionInterceptUrlRegistry {
                                        public ExpressionInterceptUrlRegistry anyRequest() { return this; }
                                        public ExpressionInterceptUrlRegistry authenticated() { return this; }
                                    }
                                }
                                """,
                        """
                                package org.springframework.security.config.annotation.web.builders;
                                import org.springframework.security.config.Customizer;
                                import org.springframework.security.config.annotation.web.configurers.ExpressionUrlAuthorizationConfigurer;
                                public class HttpSecurity {
                                    public HttpSecurity authorizeRequests(Customizer<ExpressionUrlAuthorizationConfigurer<HttpSecurity>.ExpressionInterceptUrlRegistry> customizer) throws Exception {
                                        return this;
                                    }
                                }
                                """
                )),
                java(
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;

                                class Config {
                                    void configure(HttpSecurity http) throws Exception {
                                        http.authorizeRequests(auth -> auth.anyRequest().authenticated());
                                    }
                                }
                                """,
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;

                                class Config {
                                    void configure(HttpSecurity http) throws Exception {
                                        http.authorizeHttpRequests(auth -> auth.anyRequest().authenticated());
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void noArgAuthorizeRequestsWithVars() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configurers.ExpressionUrlAuthorizationConfigurer;
                                import org.springframework.security.web.SecurityFilterChain;

                                @Configuration
                                public class JdbcSecurityConfiguration {
                                    @Bean
                                    SecurityFilterChain web(HttpSecurity http) throws Exception {
                                        ExpressionUrlAuthorizationConfigurer<HttpSecurity>.ExpressionInterceptUrlRegistry reqs = http.authorizeRequests();
                                        reqs.antMatchers("/ll").authenticated();
                                        return http.build();
                                    }
                                }
                                """,
                        """
                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Configuration;
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
                                import org.springframework.security.web.SecurityFilterChain;

                                @Configuration
                                public class JdbcSecurityConfiguration {
                                    @Bean
                                    SecurityFilterChain web(HttpSecurity http) throws Exception {
                                        AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry reqs = http.authorizeHttpRequests();
                                        reqs.antMatchers("/ll").authenticated();
                                        return http.build();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void lambdaAuthorizeRequests() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;

                                import static org.springframework.security.config.Customizer.withDefaults;

                                @EnableWebSecurity
                                public class SecurityConfig extends WebSecurityConfigurerAdapter {

                                    @Override
                                    protected void configure(HttpSecurity http) throws Exception {
                                        http
                                            .authorizeRequests(authorizeRequests ->
                                                authorizeRequests
                                                    .antMatchers("/blog/**").permitAll()
                                                    .anyRequest().authenticated()
                                            )
                                            .formLogin(formLogin ->
                                                formLogin
                                                    .loginPage("/login")
                                                    .permitAll()
                                            )
                                            .rememberMe(withDefaults());
                                    }

                                }
                                """,
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;

                                import static org.springframework.security.config.Customizer.withDefaults;

                                @EnableWebSecurity
                                public class SecurityConfig extends WebSecurityConfigurerAdapter {

                                    @Override
                                    protected void configure(HttpSecurity http) throws Exception {
                                        http
                                            .authorizeHttpRequests(authorizeRequests ->
                                                authorizeRequests
                                                    .antMatchers("/blog/**").permitAll()
                                                    .anyRequest().authenticated()
                                            )
                                            .formLogin(formLogin ->
                                                formLogin
                                                    .loginPage("/login")
                                                    .permitAll()
                                            )
                                            .rememberMe(withDefaults());
                                    }

                                }
                                """
                )
        );
    }

    @Test
    void accessExpressionToWebExpressionAuthorizationManager() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;

                                class SecurityConfig {
                                    void configure(HttpSecurity http) throws Exception {
                                        http.authorizeRequests()
                                            .antMatchers("/admin/**").access("hasRole('ADMIN') and hasIpAddress('10.0.0.0/8')")
                                            .antMatchers("/internal/**").hasIpAddress("192.168.1.0/24")
                                            .anyRequest().authenticated();
                                    }
                                }
                                """,
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.web.access.expression.WebExpressionAuthorizationManager;

                                class SecurityConfig {
                                    void configure(HttpSecurity http) throws Exception {
                                        http.authorizeHttpRequests()
                                            .antMatchers("/admin/**").access(new WebExpressionAuthorizationManager("hasRole('ADMIN') and hasIpAddress('10.0.0.0/8')"))
                                            .antMatchers("/internal/**").access(new WebExpressionAuthorizationManager("hasIpAddress('192.168.1.0/24')"))
                                            .anyRequest().authenticated();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void accessExpressionInLambda() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;

                                class SecurityConfig {
                                    void configure(HttpSecurity http) throws Exception {
                                        http.authorizeRequests(requests -> requests
                                            .antMatchers("/admin/**").access("hasRole('ADMIN')")
                                            .anyRequest().authenticated());
                                    }
                                }
                                """,
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.web.access.expression.WebExpressionAuthorizationManager;

                                class SecurityConfig {
                                    void configure(HttpSecurity http) throws Exception {
                                        http.authorizeHttpRequests(requests -> requests
                                            .antMatchers("/admin/**").access(new WebExpressionAuthorizationManager("hasRole('ADMIN')"))
                                            .anyRequest().authenticated());
                                    }
                                }
                                """
                )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
            ".antMatchers(\"/admin/**\").access(\"@webSecurity.isAdmin(authentication)\")",
            ".antMatchers(\"/admin/**\").access(ADMIN)",
            ".antMatchers(\"/admin/**\").access(\"hasPermission(null, 'admin')\")",
            ".antMatchers(\"/admin/**\").hasIpAddress(ADMIN)",
            ".antMatchers(\"/admin/**\").not().hasRole(\"GUEST\")",
            ".accessDecisionManager(null)",
            ".expressionHandler(new DefaultWebSecurityExpressionHandler())",
            ".filterSecurityInterceptorOncePerRequest(false)",
            ".withObjectPostProcessor(null)"
    })
    void keepExpressionBasedAuthorizationThatCannotBeConverted(String call) {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.web.access.expression.DefaultWebSecurityExpressionHandler;

                                class SecurityConfig {
                                    static final String ADMIN = "hasRole('ADMIN')";

                                    void configure(HttpSecurity http) throws Exception {
                                        http.authorizeRequests()
                                            %s
                                            .anyRequest().authenticated();
                                    }
                                }
                                """.formatted(call)
                )
        );
    }

    @Test
    void keepHelperMethodsConsistentWithUnconvertedChain() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configurers.ExpressionUrlAuthorizationConfigurer;

                                class SecurityConfig {
                                    void configure(HttpSecurity http) throws Exception {
                                        rules(http.authorizeRequests());
                                    }

                                    void rules(ExpressionUrlAuthorizationConfigurer<HttpSecurity>.ExpressionInterceptUrlRegistry registry) {
                                        registry.anyRequest().not().anonymous();
                                    }
                                }
                                """
                )
        );
    }

    @Nested
    class Kotlin {

        @Test
        void chainedAuthorizeRequests() {
            rewriteRun(
                    //language=kotlin
                    kotlin(
                            """
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity

                                    class SecurityConfig {
                                        fun configure(http: HttpSecurity) {
                                            http.csrf().disable()
                                                .authorizeRequests()
                                                .antMatchers("/actuator/**").permitAll()
                                                .anyRequest().authenticated()
                                                .and().httpBasic()
                                        }
                                    }
                                    """,
                            """
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity

                                    class SecurityConfig {
                                        fun configure(http: HttpSecurity) {
                                            http.csrf().disable()
                                                .authorizeHttpRequests()
                                                .antMatchers("/actuator/**").permitAll()
                                                .anyRequest().authenticated()
                                                .and().httpBasic()
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void trailingLambda() {
            rewriteRun(
                    //language=kotlin
                    kotlin(
                            """
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity

                                    class SecurityConfig {
                                        fun configure(http: HttpSecurity) {
                                            http.authorizeRequests { requests ->
                                                requests.antMatchers("/public/**").permitAll()
                                                    .anyRequest().authenticated()
                                            }
                                        }
                                    }
                                    """,
                            """
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity

                                    class SecurityConfig {
                                        fun configure(http: HttpSecurity) {
                                            http.authorizeHttpRequests { requests ->
                                                requests.antMatchers("/public/**").permitAll()
                                                    .anyRequest().authenticated()
                                            }
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void parenthesizedLambda() {
            rewriteRun(
                    //language=kotlin
                    kotlin(
                            """
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity

                                    class SecurityConfig {
                                        fun configure(http: HttpSecurity) {
                                            http.authorizeRequests({ it.anyRequest().authenticated() })
                                        }
                                    }
                                    """,
                            """
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity

                                    class SecurityConfig {
                                        fun configure(http: HttpSecurity) {
                                            http.authorizeHttpRequests({ it.anyRequest().authenticated() })
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void accessExpressionToWebExpressionAuthorizationManager() {
            rewriteRun(
                    //language=kotlin
                    kotlin(
                            """
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity

                                    class SecurityConfig {
                                        fun configure(http: HttpSecurity) {
                                            http.authorizeRequests()
                                                .antMatchers("/admin/**").access("hasRole('ADMIN')")
                                                .antMatchers("/internal/**").hasIpAddress("192.168.1.0/24")
                                                .anyRequest().authenticated()
                                        }
                                    }
                                    """,
                            """
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.web.access.expression.WebExpressionAuthorizationManager

                                    class SecurityConfig {
                                        fun configure(http: HttpSecurity) {
                                            http.authorizeHttpRequests()
                                                .antMatchers("/admin/**").access(WebExpressionAuthorizationManager("hasRole('ADMIN')"))
                                                .antMatchers("/internal/**").access(WebExpressionAuthorizationManager("hasIpAddress('192.168.1.0/24')"))
                                                .anyRequest().authenticated()
                                        }
                                    }
                                    """
                    )
            );
        }

        @ParameterizedTest
        @ValueSource(strings = {
                ".antMatchers(\"/admin/**\").access(\"@webSecurity.isAdmin(authentication)\")",
                ".antMatchers(\"/admin/**\").access(ADMIN)",
                ".antMatchers(\"/admin/**\").not().hasRole(\"GUEST\")",
                ".expressionHandler(DefaultWebSecurityExpressionHandler())"
        })
        void keepExpressionBasedAuthorizationThatCannotBeConverted(String call) {
            rewriteRun(
                    //language=kotlin
                    kotlin(
                            """
                                    import org.springframework.security.config.annotation.web.builders.HttpSecurity
                                    import org.springframework.security.web.access.expression.DefaultWebSecurityExpressionHandler

                                    const val ADMIN = "hasRole('ADMIN')"

                                    class SecurityConfig {
                                        fun configure(http: HttpSecurity) {
                                            http.authorizeRequests()
                                                %s
                                                .anyRequest().authenticated()
                                        }
                                    }
                                    """.formatted(call)
                    )
            );
        }
    }
}
