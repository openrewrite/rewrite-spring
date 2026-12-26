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
package org.openrewrite.java.spring;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.tree.J;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.openrewrite.java.Assertions.java;

class RenameBeanTest implements RewriteTest {
    @Override
    public void defaults(RecipeSpec spec) {
        spec
                .recipe(new RenameBean("sample.MyType", "foo", "bar"))
                .parser(JavaParser.fromJavaVersion()
                        //language=java
                        .dependsOn(
                                """
                                        package sample;
                                        class MyType {}
                                        """,
                                """
                                        package sample;
                                        @interface MyAnnotation {
                                            String value() default "";
                                        }
                                        """
                        )
                        .classpathFromResources(new InMemoryExecutionContext(), "spring-context-6.2", "spring-beans-6.+")
                );
    }

    @Nested
    class Declarations {

        @Nested
        class BeanMethods {
            @DocumentExample
            @Test
            void impliedName() {
                rewriteRun(
                        //language=java
                        java(
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Bean;
                                        import sample.MyType;

                                        class A {
                                            @Bean
                                            public MyType foo() {
                                                return new MyType();
                                            }
                                        }
                                        """,
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Bean;
                                        import sample.MyType;

                                        class A {
                                            @Bean
                                            public MyType bar() {
                                                return new MyType();
                                            }
                                        }
                                        """
                        )
                );
            }

            @Test
            void impliedNameNullType() {
                rewriteRun(
                        spec -> spec.recipe(new RenameBean(null, "foo", "bar")),
                        //language=java
                        java(
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Bean;
                                        import sample.MyType;

                                        class A {
                                            @Bean
                                            public MyType foo() {
                                                return new MyType();
                                            }
                                        }
                                        """,
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Bean;
                                        import sample.MyType;

                                        class A {
                                            @Bean
                                            public MyType bar() {
                                                return new MyType();
                                            }
                                        }
                                        """
                        )
                );
            }

            @Test
            void explicitNameValueParam() {
                rewriteRun(
                        //language=java
                        java(
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Bean;
                                        import sample.MyType;

                                        class A {
                                            @Bean(value = "foo")
                                            public MyType beanMethod() {
                                                return new MyType();
                                            }
                                        }
                                        """,
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Bean;
                                        import sample.MyType;

                                        class A {
                                            @Bean(value = "bar")
                                            public MyType beanMethod() {
                                                return new MyType();
                                            }
                                        }
                                        """
                        )
                );
            }

            @Test
            void explicitName() {
                rewriteRun(
                        //language=java
                        java(
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Bean;
                                        import sample.MyType;

                                        class A {
                                            @Bean("foo")
                                            public MyType beanMethod() {
                                                return new MyType();
                                            }
                                        }
                                        """,
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Bean;
                                        import sample.MyType;

                                        class A {
                                            @Bean("bar")
                                            public MyType beanMethod() {
                                                return new MyType();
                                            }
                                        }
                                        """
                        )
                );
            }

            @Test
            void explicitNameNameParam() {
                rewriteRun(
                        //language=java
                        java(
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Bean;
                                        import sample.MyType;

                                        class A {
                                            @Bean(name = "foo")
                                            public MyType beanMethod() {
                                                return new MyType();
                                            }
                                        }
                                        """,
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Bean;
                                        import sample.MyType;

                                        class A {
                                            @Bean(name = "bar")
                                            public MyType beanMethod() {
                                                return new MyType();
                                            }
                                        }
                                        """
                        )
                );
            }

            @Test
            void explicitNameMultiNameParam() {
                rewriteRun(
                        //language=java
                        java(
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Bean;
                                        import sample.MyType;

                                        class A {
                                            @Bean(name = { "foo", "somethingElse" })
                                            public MyType beanMethod() {
                                                return new MyType();
                                            }
                                        }
                                        """,
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Bean;
                                        import sample.MyType;

                                        class A {
                                            @Bean(name = { "bar", "somethingElse" })
                                            public MyType beanMethod() {
                                                return new MyType();
                                            }
                                        }
                                        """
                        )
                );
            }

            @Test
            void qualifierName() {
                rewriteRun(
                        //language=java
                        java(
                                """
                                        package sample;

                                        import org.springframework.beans.factory.annotation.Qualifier;
                                        import org.springframework.context.annotation.Bean;
                                        import sample.MyType;

                                        class A {
                                            @Bean
                                            @Qualifier("foo")
                                            public MyType myType() {
                                                return new MyType();
                                            }
                                        }
                                        """,
                                """
                                        package sample;

                                        import org.springframework.beans.factory.annotation.Qualifier;
                                        import org.springframework.context.annotation.Bean;
                                        import sample.MyType;

                                        class A {
                                            @Bean
                                            @Qualifier("bar")
                                            public MyType myType() {
                                                return new MyType();
                                            }
                                        }
                                        """
                        )
                );
            }

            @Test
            void qualifierNameNullType() {
                rewriteRun(
                        spec -> spec.recipe(new RenameBean(null, "foo", "bar")),
                        //language=java
                        java(
                                """
                                        package sample;

                                        import org.springframework.beans.factory.annotation.Qualifier;
                                        import org.springframework.context.annotation.Bean;
                                        import sample.MyType;

                                        class A {
                                            @Bean
                                            @Qualifier("foo")
                                            public MyType myType() {
                                                return new MyType();
                                            }
                                        }
                                        """,
                                """
                                        package sample;

                                        import org.springframework.beans.factory.annotation.Qualifier;
                                        import org.springframework.context.annotation.Bean;
                                        import sample.MyType;

                                        class A {
                                            @Bean
                                            @Qualifier("bar")
                                            public MyType myType() {
                                                return new MyType();
                                            }
                                        }
                                        """
                        )
                );
            }

            @Test
            void wrongQualifierName() {
                rewriteRun(
                        //language=java
                        java(
                                """
                                        package sample;

                                        import org.springframework.beans.factory.annotation.Qualifier;
                                        import org.springframework.context.annotation.Bean;
                                        import sample.MyType;

                                        class A {
                                            @Bean
                                            @Qualifier("fooz")
                                            public MyType myType() {
                                                return new MyType();
                                            }
                                        }
                                        """
                        )
                );
            }

            @Test
            void wrongBeanName() {
                rewriteRun(
                        //language=java
                        java(
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Bean;
                                        import sample.MyType;

                                        class A {
                                            @Bean({ "fooz" })
                                            public MyType myType() {
                                                return new MyType();
                                            }
                                        }
                                        """
                        )
                );
            }

            @Test
            void wrongImpliedName() {
                rewriteRun(
                        //language=java
                        java(
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Bean;
                                        import sample.MyType;

                                        class A {
                                            @Bean
                                            public MyType myType() {
                                                return new MyType();
                                            }
                                        }
                                        """
                        )
                );
            }

            @Test
            void wrongType() {
                rewriteRun(
                        //language=java
                        java(
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Bean;
                                        import sample.MyType;

                                        class A {
                                            @Bean
                                            public String foo() {
                                                return "";
                                            }
                                        }
                                        """
                        )
                );
            }

            @Test
            void wrongTypeWithExplicitName() {
                rewriteRun(
                        //language=java
                        java(
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Bean;
                                        import sample.MyType;

                                        class A {
                                            @Bean("foo")
                                            public String myBean() {
                                                return "";
                                            }
                                        }
                                        """
                        )
                );
            }

            @Test
            void wrongAnnotation() {
                rewriteRun(
                        //language=java
                        java(
                                """
                                        package sample;

                                        import sample.MyAnnotation;
                                        import sample.MyType;

                                        class A {
                                            @MyAnnotation
                                            public String foo() {
                                                return "";
                                            }
                                        }
                                        """
                        )
                );
            }
        }

        @Nested
        class BeanClasses {

            @DocumentExample
            @Test
            void impliedName() {
                rewriteRun(
                        spec -> spec.recipe(new RenameBean("sample.Foo", "foo", "bar")),
                        //language=java
                        java(
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Configuration;
                                        import sample.MyType;

                                        @Configuration
                                        class Foo {
                                        }
                                        """,
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Configuration;
                                        import sample.MyType;

                                        @Configuration
                                        class Bar {
                                        }
                                        """
                        )
                );
            }

            @Test
            void impliedNameNullType() {
                rewriteRun(
                        spec -> spec.recipe(new RenameBean(null, "foo", "bar")),
                        //language=java
                        java(
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Configuration;
                                        import sample.MyType;

                                        @Configuration
                                        class Foo {
                                        }
                                        """,
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Configuration;
                                        import sample.MyType;

                                        @Configuration
                                        class Bar {
                                        }
                                        """
                        )
                );
            }

            @Test
            void explicitName() {
                rewriteRun(
                        spec -> spec.recipe(new RenameBean("sample.Foo", "foo", "bar")),
                        //language=java
                        java(
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Configuration;
                                        import sample.MyType;

                                        @Configuration("foo")
                                        class Foo {
                                        }
                                        """,
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Configuration;
                                        import sample.MyType;

                                        @Configuration("bar")
                                        class Foo {
                                        }
                                        """
                        )
                );
            }

            @Test
            void explicitNameNullType() {
                rewriteRun(
                        spec -> spec.recipe(new RenameBean(null, "foo", "bar")),
                        //language=java
                        java(
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Configuration;
                                        import sample.MyType;

                                        @Configuration("foo")
                                        class Foo {
                                        }
                                        """,
                                """
                                        package sample;

                                        import org.springframework.context.annotation.Configuration;
                                        import sample.MyType;

                                        @Configuration("bar")
                                        class Foo {
                                        }
                                        """
                        )
                );
            }

            @Test
            void qualifierName() {
                rewriteRun(
                        spec -> spec.recipe(new RenameBean("sample.Foo", "fooz", "barz")),
                        //language=java
                        java(
                                """
                                        package sample;

                                        import org.springframework.beans.factory.annotation.Qualifier;
                                        import org.springframework.context.annotation.Configuration;
                                        import sample.MyType;

                                        @Configuration
                                        @Qualifier("fooz")
                                        class Foo {
                                        }
                                        """,
                                """
                                        package sample;

                                        import org.springframework.beans.factory.annotation.Qualifier;
                                        import org.springframework.context.annotation.Configuration;
                                        import sample.MyType;

                                        @Configuration
                                        @Qualifier("barz")
                                        class Foo {
                                        }
                                        """
                        )
                );
            }

            @Test
            void wrongQualifierName() {
                rewriteRun(
                        spec -> spec.recipe(new RenameBean("sample.Foo", "foo", "bar")),
                        //language=java
                        java(
                                """
                                        package sample;

                                        import org.springframework.beans.factory.annotation.Qualifier;
                                        import org.springframework.context.annotation.Configuration;
                                        import sample.MyType;

                                        @Configuration
                                        @Qualifier("fooz")
                                        class Foo {
                                        }
                                        """
                        )
                );
            }

            @Test
            void wrongType() {
                rewriteRun(
                        spec -> spec.recipe(new RenameBean("sample.Foo", "foo", "bar")),
                        //language=java
                        java(
                                """
                                        package sample;

                                        import org.springframework.beans.factory.annotation.Qualifier;
                                        import org.springframework.context.annotation.Configuration;
                                        import sample.MyType;

                                        @Configuration("foo")
                                        class A {
                                        }
                                        """
                        )
                );
            }

            @Test
            void wrongAnnotation() {
                rewriteRun(
                        spec -> spec.recipe(new RenameBean("sample.Foo", "foo", "bar")),
                        //language=java
                        java(
                                """
                                        package sample;

                                        import org.springframework.beans.factory.annotation.Qualifier;
                                        import sample.MyAnnotation;
                                        import sample.MyType;

                                        @MyAnnotation("foo")
                                        class A {
                                        }
                                        """
                        )
                );
            }
        }
    }

    @Nested
    class Usages {

        @DocumentExample
        @Test
        void parameterUsage() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    package sample;

                                    import org.springframework.beans.factory.annotation.Qualifier;
                                    import org.springframework.context.annotation.Bean;
                                    import org.springframework.context.annotation.Configuration;
                                    import sample.MyType;

                                    @Configuration
                                    class A {
                                        @Bean
                                        public String myBean(@Qualifier("foo") MyType myType) {
                                            return "";
                                        }
                                    }
                                    """,
                            """
                                    package sample;

                                    import org.springframework.beans.factory.annotation.Qualifier;
                                    import org.springframework.context.annotation.Bean;
                                    import org.springframework.context.annotation.Configuration;
                                    import sample.MyType;

                                    @Configuration
                                    class A {
                                        @Bean
                                        public String myBean(@Qualifier("bar") MyType myType) {
                                            return "";
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void parameterUsageNullType() {
            rewriteRun(
                    spec -> spec.recipe(new RenameBean(null, "foo", "bar")),
                    //language=java
                    java(
                            """
                                    package sample;

                                    import org.springframework.beans.factory.annotation.Qualifier;
                                    import org.springframework.context.annotation.Bean;
                                    import org.springframework.context.annotation.Configuration;
                                    import sample.MyType;

                                    @Configuration
                                    class A {
                                        @Bean
                                        public String myBean(@Qualifier("foo") MyType myType) {
                                            return "";
                                        }
                                    }
                                    """,
                            """
                                    package sample;

                                    import org.springframework.beans.factory.annotation.Qualifier;
                                    import org.springframework.context.annotation.Bean;
                                    import org.springframework.context.annotation.Configuration;
                                    import sample.MyType;

                                    @Configuration
                                    class A {
                                        @Bean
                                        public String myBean(@Qualifier("bar") MyType myType) {
                                            return "";
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void parameterWrongType() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    package sample;

                                    import org.springframework.beans.factory.annotation.Qualifier;
                                    import org.springframework.context.annotation.Bean;
                                    import org.springframework.context.annotation.Configuration;
                                    import sample.MyType;

                                    @Configuration
                                    class A {
                                        @Bean
                                        public String myBean(@Qualifier("foo") String myString) {
                                            return "";
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void parameterWrongName() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    package sample;

                                    import org.springframework.beans.factory.annotation.Qualifier;
                                    import org.springframework.context.annotation.Bean;
                                    import org.springframework.context.annotation.Configuration;
                                    import sample.MyType;

                                    @Configuration
                                    class A {
                                        @Bean
                                        public String myBean(@Qualifier("fooz") MyType myType) {
                                            return "";
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void parameterNoName() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    package sample;

                                    import org.springframework.context.annotation.Bean;
                                    import org.springframework.context.annotation.Configuration;
                                    import sample.MyType;

                                    @Configuration
                                    class A {
                                        @Bean
                                        public String myBean(MyType myType) {
                                            return "";
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void fieldUsage() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    package sample;

                                    import org.springframework.beans.factory.annotation.Qualifier;
                                    import org.springframework.context.annotation.Configuration;
                                    import sample.MyType;

                                    @Configuration
                                    class A {
                                        @Qualifier("foo")
                                        private MyType myType;
                                    }
                                    """,
                            """
                                    package sample;

                                    import org.springframework.beans.factory.annotation.Qualifier;
                                    import org.springframework.context.annotation.Configuration;
                                    import sample.MyType;

                                    @Configuration
                                    class A {
                                        @Qualifier("bar")
                                        private MyType myType;
                                    }
                                    """
                    )
            );
        }

        @Test
        void fieldWrongType() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    package sample;

                                    import org.springframework.beans.factory.annotation.Qualifier;
                                    import org.springframework.context.annotation.Configuration;
                                    import sample.MyType;

                                    @Configuration
                                    class A {
                                        @Qualifier("foo")
                                        private String myString;
                                    }
                                    """
                    )
            );
        }

        @Test
        void fieldWrongName() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    package sample;

                                    import org.springframework.beans.factory.annotation.Qualifier;
                                    import org.springframework.context.annotation.Configuration;
                                    import sample.MyType;

                                    @Configuration
                                    class A {
                                        @Qualifier("fooz")
                                        private MyType myTye;
                                    }
                                    """
                    )
            );
        }

        @Test
        void fieldNoName() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    package sample;

                                    import org.springframework.context.annotation.Configuration;
                                    import sample.MyType;

                                    @Configuration
                                    class A {
                                        private MyType myTye;
                                    }
                                    """
                    )
            );
        }

        @Test
        void renamesMethodDeclarationAndUsageInOtherFile() {
            rewriteRun(
                    spec -> spec.recipe(new RenameBean(null, "beanMethod", "newBeanMethod")),
                    //language=java
                    java(
                            """
                                    package sample;

                                    import org.springframework.context.annotation.Bean;
                                    import org.springframework.context.annotation.Configuration;

                                    @Configuration
                                    public class TestConfiguration {

                                        @Bean
                                        public void beanMethod() {
                                        }
                                    }
                                    """,
                            """
                                    package sample;

                                    import org.springframework.context.annotation.Bean;
                                    import org.springframework.context.annotation.Configuration;

                                    @Configuration
                                    public class TestConfiguration {

                                        @Bean
                                        public void newBeanMethod() {
                                        }
                                    }
                                    """
                    ),
                    //language=java
                    java(
                            """
                                    package sample;

                                    public class TestClass {

                                        TestConfiguration testConfig;

                                        void testMethod() {
                                            testConfig.beanMethod();
                                        }
                                    }
                                    """,
                            """
                                    package sample;

                                    public class TestClass {

                                        TestConfiguration testConfig;

                                        void testMethod() {
                                            testConfig.newBeanMethod();
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void renamesClassBeanUsagesInOtherFiles() {
            rewriteRun(
                    spec -> spec.recipe(new RenameBean(null, "testConfiguration", "newTestConfiguration")),
                    //language=java
                    java(
                            """
                                    package sample;

                                    import org.springframework.context.annotation.Bean;
                                    import org.springframework.context.annotation.Configuration;

                                    @Configuration
                                    public class TestConfiguration {
                                    }
                                    """,
                            """
                                    package sample;

                                    import org.springframework.context.annotation.Bean;
                                    import org.springframework.context.annotation.Configuration;

                                    @Configuration
                                    public class NewTestConfiguration {
                                    }
                                    """
                    ),
                    //language=java
                    java(
                            """
                                    package sample;

                                    import org.springframework.beans.factory.annotation.Autowired;
                                    import org.springframework.stereotype.Service;

                                    @Service
                                    public class MyClass {
                                      @Autowired
                                      TestConfiguration testConfig;
                                    }
                                    """,
                            """
                                    package sample;

                                    import org.springframework.beans.factory.annotation.Autowired;
                                    import org.springframework.stereotype.Service;

                                    @Service
                                    public class MyClass {
                                      @Autowired
                                      NewTestConfiguration testConfig;
                                    }
                                    """
                    )
            );
        }
    }

    @Nested
    class FromDeclaration {
        @Test
        void beanMethodWithExplicitName() {
            J.CompilationUnit cu = parse(
                    //language=java
                    """
                            package sample;

                            import org.springframework.context.annotation.Bean;
                            import org.springframework.context.annotation.Configuration;

                            @Configuration
                            class Config {
                                @Bean("foo")
                                MyType myType() {
                                    return null;
                                }
                            }
                            """
            );
            var found = new JavaIsoVisitor<List<RenameBean>>() {
                @Override
                public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration method, List<RenameBean> found) {
                    found.add(RenameBean.fromDeclaration(getCursor(), "bar"));
                    return method;
                }
            }.reduce(cu, new ArrayList<RenameBean>());
            assertThat(found).containsExactly(new RenameBean("sample.MyType", "foo", "bar"));
        }

        @Test
        void componentWithImpliedName() {
            J.CompilationUnit cu = parse(
                    //language=java
                    """
                            package sample;

                            import org.springframework.stereotype.Component;

                            @Component
                            class MyComponent {
                            }
                            """
            );
            var found = new JavaIsoVisitor<List<RenameBean>>() {
                @Override
                public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, List<RenameBean> found) {
                    found.add(RenameBean.fromDeclaration(getCursor(), "bar"));
                    return classDecl;
                }
            }.reduce(cu, new ArrayList<RenameBean>());
            assertThat(found).containsExactly(new RenameBean("sample.MyComponent", "myComponent", "bar"));
        }

        private J.CompilationUnit parse(String source) {
            return (J.CompilationUnit) JavaParser.fromJavaVersion()
                    .dependsOn(
                            //language=java
                            """
                                    package sample;
                                    class MyType {}
                                    """
                    )
                    .classpathFromResources(new InMemoryExecutionContext(), "spring-context-6.2")
                    .build()
                    .parse(new InMemoryExecutionContext(), source)
                    .findFirst()
                    .orElseThrow(IllegalStateException::new);
        }
    }
}
