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

import org.intellij.lang.annotations.Language;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeQualityValidation;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;
import org.openrewrite.test.TypeValidation;

import static org.openrewrite.java.Assertions.java;
import static org.openrewrite.java.Assertions.mavenProject;
import static org.openrewrite.maven.Assertions.pomXml;

@SuppressWarnings("MethodMayBeStatic")
class ConditionalOnBeanAnyNestedConditionTest implements RewriteTest {
    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new ConditionalOnBeanAnyNestedCondition())
                .parser(JavaParser.fromJavaVersion()
                        .classpathFromResources(new InMemoryExecutionContext(), "spring-boot-autoconfigure-1.+", "spring-context-5.+"));
    }

    @DocumentExample
    @Test
    void twoConditionalAnnotationsWithSameMultipleClassCandidatesReversed() {
        //language=java
        rewriteRun(
                // The `Aa.class` and `Bb.class` references in the annotations the recipe writes are typed by a template that cannot resolve the user's classes
                spec -> spec.recipeQualityValidation(RecipeQualityValidation.all().types(TypeValidation.all().identifiers(false))),
                java(
                        """
                                import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
                                import org.springframework.context.annotation.Bean;

                                class ThingOne {}

                                class ThingTwo {}

                                class Aa {}

                                class Bb {}

                                class ConfigClass {
                                    @Bean
                                    @ConditionalOnBean({Aa.class, Bb.class})
                                    public ThingOne thingOne() {
                                        return new ThingOne();
                                    }
                                    @Bean
                                    @ConditionalOnBean({Bb.class, Aa.class})
                                    public ThingTwo thingTwo() {
                                        return new ThingTwo();
                                    }
                                }
                                """,
                        """
                                import org.springframework.boot.autoconfigure.condition.AnyNestedCondition;
                                import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Conditional;

                                class ThingOne {}

                                class ThingTwo {}

                                class Aa {}

                                class Bb {}

                                class ConfigClass {
                                    @Bean
                                    @Conditional(ConditionAaOrBb.class)
                                    public ThingOne thingOne() {
                                        return new ThingOne();
                                    }
                                    @Bean
                                    @Conditional(ConditionAaOrBb.class)
                                    public ThingTwo thingTwo() {
                                        return new ThingTwo();
                                    }

                                    private static class ConditionAaOrBb extends AnyNestedCondition {
                                        ConditionAaOrBb() {
                                            super(ConfigurationPhase.REGISTER_BEAN);
                                        }

                                        @ConditionalOnBean(Aa.class)
                                        class AaCondition {
                                        }

                                        @ConditionalOnBean(Bb.class)
                                        class BbCondition {
                                        }
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void conditionalAnnotationSingleClassCandidateNoChange() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
                                import org.springframework.context.annotation.Bean;

                                class Aa {}

                                class ThingOne {}

                                class ThingTwo {}

                                class ConfigClass {
                                    @Bean
                                    @ConditionalOnBean({Aa.class})
                                    public ThingOne thingOne() {
                                        return new ThingOne();
                                    }

                                    @Bean
                                    @ConditionalOnBean(Aa.class)
                                    public ThingTwo thingTwo() {
                                        return new ThingTwo();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void conditionalAnnotationMultipleClassCandidates() {
        //language=java
        rewriteRun(
                // The `Aa.class` references in the annotations the recipe writes are typed by a template that cannot resolve the user's classes
                spec -> spec.recipeQualityValidation(RecipeQualityValidation.all().types(TypeValidation.all().identifiers(false))),
                java(
                        """
                                class Aa {}
                                class Bb {}
                                class Cc {}
                                """
                ),
                java(
                        """
                                import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
                                import org.springframework.context.annotation.Bean;

                                class ThingOneTwo {}

                                class ThingOneTwoThree {}

                                class ThingFour {}

                                class ConfigClass {
                                    @Bean
                                    @ConditionalOnBean({Aa.class, Bb.class})
                                    public ThingOneTwo thingOneTwo() {
                                        return new ThingOneTwo();
                                    }

                                    @Bean
                                    @ConditionalOnBean({Aa.class, Bb.class})
                                    public ThingOneTwoThree thingOneTwoThree() {
                                        return new ThingOneTwoThree();
                                    }

                                    @Bean
                                    @ConditionalOnBean({Cc.class, Bb.class})
                                    public ThingFour thingFour() {
                                        return new ThingFour();
                                    }
                                }
                                """,
                        """
                                import org.springframework.boot.autoconfigure.condition.AnyNestedCondition;
                                import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Conditional;

                                class ThingOneTwo {}

                                class ThingOneTwoThree {}

                                class ThingFour {}

                                class ConfigClass {
                                    @Bean
                                    @Conditional(ConditionAaOrBb.class)
                                    public ThingOneTwo thingOneTwo() {
                                        return new ThingOneTwo();
                                    }

                                    @Bean
                                    @Conditional(ConditionAaOrBb.class)
                                    public ThingOneTwoThree thingOneTwoThree() {
                                        return new ThingOneTwoThree();
                                    }

                                    @Bean
                                    @Conditional(ConditionBbOrCc.class)
                                    public ThingFour thingFour() {
                                        return new ThingFour();
                                    }

                                    private static class ConditionAaOrBb extends AnyNestedCondition {
                                        ConditionAaOrBb() {
                                            super(ConfigurationPhase.REGISTER_BEAN);
                                        }

                                        @ConditionalOnBean(Aa.class)
                                        class AaCondition {
                                        }

                                        @ConditionalOnBean(Bb.class)
                                        class BbCondition {
                                        }
                                    }

                                    private static class ConditionBbOrCc extends AnyNestedCondition {
                                        ConditionBbOrCc() {
                                            super(ConfigurationPhase.REGISTER_BEAN);
                                        }

                                        @ConditionalOnBean(Bb.class)
                                        class BbCondition {
                                        }

                                        @ConditionalOnBean(Cc.class)
                                        class CcCondition {
                                        }
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void simpleConditionalAnnotationMultipleTypeClassNames() {
        //language=java
        rewriteRun(
                // The `ConditionAaOrBb.class` reference in the annotation the recipe writes names the class it generates in the same template, which the template cannot type
                spec -> spec.recipeQualityValidation(RecipeQualityValidation.all().types(TypeValidation.all().identifiers(false))),
                java(
                        """
                                import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
                                import org.springframework.context.annotation.Bean;

                                class ThingOneTwo {
                                }

                                class ConfigClass {
                                    @Bean
                                    @ConditionalOnBean(type = {"com.foo.Aa.class", "com.foo.Bb.class"})
                                    public ThingOneTwo thingOneTwo() {
                                        return new ThingOneTwo();
                                    }
                                }
                                """,
                        """
                                import org.springframework.boot.autoconfigure.condition.AnyNestedCondition;
                                import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
                                import org.springframework.context.annotation.Bean;
                                import org.springframework.context.annotation.Conditional;

                                class ThingOneTwo {
                                }

                                class ConfigClass {
                                    @Bean
                                    @Conditional(ConditionAaOrBb.class)
                                    public ThingOneTwo thingOneTwo() {
                                        return new ThingOneTwo();
                                    }

                                    private static class ConditionAaOrBb extends AnyNestedCondition {
                                        ConditionAaOrBb() {
                                            super(ConfigurationPhase.REGISTER_BEAN);
                                        }

                                        @ConditionalOnBean(type = "com.foo.Aa.class")
                                        class AaCondition {
                                        }

                                        @ConditionalOnBean(type = "com.foo.Bb.class")
                                        class BbCondition {
                                        }
                                    }
                                }
                                """
                )
        );
    }

    @Nested
    class NoChange {

        @Test
        void otherAttributesWouldBeLost() {
            //language=java
            rewriteRun(
                    java(
                            """
                                    import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
                                    import org.springframework.boot.autoconfigure.condition.SearchStrategy;
                                    import org.springframework.context.annotation.Bean;

                                    class ConfigClass {
                                        @Bean
                                        @ConditionalOnBean(type = {"com.foo.Aa", "com.foo.Bb"}, search = SearchStrategy.CURRENT)
                                        public String thing() {
                                            return "";
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void fullyQualifiedClassLiteral() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    package com.foo;
                                    public class Aa {}
                                    """
                    ),
                    //language=java
                    java(
                            """
                                    import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
                                    import org.springframework.context.annotation.Bean;

                                    class Bb {}

                                    class ConfigClass {
                                        @Bean
                                        @ConditionalOnBean({com.foo.Aa.class, Bb.class})
                                        public String thing() {
                                            return "";
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void typeNameFromConstant() {
            //language=java
            rewriteRun(
                    java(
                            """
                                    import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
                                    import org.springframework.context.annotation.Bean;

                                    class ConfigClass {
                                        static final String AA = "com.foo.Aa";

                                        @Bean
                                        @ConditionalOnBean(type = {AA, "com.foo.Bb"})
                                        public String thing() {
                                            return "";
                                        }
                                    }
                                    """
                    )
            );
        }
    }

    @Nested
    class Boot1Gated implements RewriteTest {

        private static final @Language("xml") String POM_BOOT_1 = """
                <project>
                    <groupId>com.example</groupId>
                    <artifactId>foo</artifactId>
                    <version>1.0.0</version>
                    <dependencies>
                      <dependency>
                        <groupId>org.springframework.boot</groupId>
                        <artifactId>spring-boot-autoconfigure</artifactId>
                        <version>1.5.22.RELEASE</version>
                      </dependency>
                    </dependencies>
                </project>
                """;

        private static final @Language("xml") String POM_BOOT_2 = """
                <project>
                    <groupId>com.example</groupId>
                    <artifactId>foo</artifactId>
                    <version>1.0.0</version>
                    <dependencies>
                      <dependency>
                        <groupId>org.springframework.boot</groupId>
                        <artifactId>spring-boot-autoconfigure</artifactId>
                        <version>2.7.18</version>
                      </dependency>
                    </dependencies>
                </project>
                """;

        @Override
        public void defaults(RecipeSpec spec) {
            spec.recipeFromResources("org.openrewrite.java.spring.boot2.ConditionalOnBeanAnyNestedConditionBoot1")
                    .parser(JavaParser.fromJavaVersion()
                            .classpathFromResources(new InMemoryExecutionContext(), "spring-boot-autoconfigure-1.+", "spring-context-5.+"));
        }

        @Test
        void noChangeOnSpringBoot2() {
            rewriteRun(
                    spec -> spec
                            .parser(JavaParser.fromJavaVersion()
                                    .classpathFromResources(new InMemoryExecutionContext(), "spring-boot-autoconfigure-2.7", "spring-context-5.+")),
                    mavenProject("project",
                            pomXml(POM_BOOT_2),
                            //language=java
                            java(
                                    """
                                            import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
                                            import org.springframework.context.annotation.Bean;
                                            import org.springframework.context.annotation.Configuration;

                                            class FooService {}
                                            class BarService {}
                                            class MyBean {}

                                            @Configuration
                                            class ConditionalOnBeanAnyNestedIssue {

                                                @Bean
                                                @ConditionalOnBean({FooService.class, BarService.class})
                                                public MyBean myBean() {
                                                    return new MyBean();
                                                }
                                            }
                                            """
                            )
                    )
            );
        }

        @Test
        void transformsOnSpringBoot1() {
            rewriteRun(
                    // The `Aa.class` and `Bb.class` references in the annotations the recipe writes are typed by a template that cannot resolve the user's classes
                    spec -> spec.recipeQualityValidation(RecipeQualityValidation.all().types(TypeValidation.all().identifiers(false))),
                    mavenProject("project",
                            pomXml(POM_BOOT_1),
                            //language=java
                            java(
                                    """
                                            import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
                                            import org.springframework.context.annotation.Bean;

                                            class ThingOne {}

                                            class Aa {}

                                            class Bb {}

                                            class ConfigClass {
                                                @Bean
                                                @ConditionalOnBean({Aa.class, Bb.class})
                                                public ThingOne thingOne() {
                                                    return new ThingOne();
                                                }
                                            }
                                            """,
                                    """
                                            import org.springframework.boot.autoconfigure.condition.AnyNestedCondition;
                                            import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
                                            import org.springframework.context.annotation.Bean;
                                            import org.springframework.context.annotation.Conditional;

                                            class ThingOne {}

                                            class Aa {}

                                            class Bb {}

                                            class ConfigClass {
                                                @Bean
                                                @Conditional(ConditionAaOrBb.class)
                                                public ThingOne thingOne() {
                                                    return new ThingOne();
                                                }

                                                private static class ConditionAaOrBb extends AnyNestedCondition {
                                                    ConditionAaOrBb() {
                                                        super(ConfigurationPhase.REGISTER_BEAN);
                                                    }

                                                    @ConditionalOnBean(Aa.class)
                                                    class AaCondition {
                                                    }

                                                    @ConditionalOnBean(Bb.class)
                                                    class BbCondition {
                                                    }
                                                }
                                            }
                                            """
                            )
                    )
            );
        }
    }
}
