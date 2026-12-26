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
package org.openrewrite.java.spring.boot2;

import org.junit.jupiter.api.Test;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;
import org.openrewrite.test.TypeValidation;

import static org.openrewrite.java.Assertions.java;

class LegacyHttpSecurityTest implements RewriteTest {
    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new HttpSecurityLambdaDsl())
                .parser(JavaParser.fromJavaVersion()
                        .classpathFromResources(new InMemoryExecutionContext(),
                                "spring-beans-5",
                                "spring-context-5",
                                "spring-boot-2.7",
                                "spring-security-config-5.8",
                                "spring-security-core-5.8",
                                "spring-security-web-5.8",
                                "spring-web-5.3",
                                "spring-core-5"));
    }

    @Test
    void dontUseUnavailableMethods() {
        //language=java
        rewriteRun(
                // The methods the test calls on `http` are unavailable on the classpath, so the `http` identifier has no type.
                spec -> spec.typeValidationOptions(TypeValidation.all().identifiers(false)),
                java(
                        """
                                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                                import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
                                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;

                                @EnableWebSecurity
                                public class ConventionalSecurityConfig extends WebSecurityConfigurerAdapter {
                                    @Override
                                    protected void configure(HttpSecurity http) throws Exception {
                                        http
                                            .authorizeRequests()
                                                .antMatchers("/blog/**").permitAll()
                                                .anyRequest().authenticated();
                                    }
                                }
                                """
                )
        );
    }
}
