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
package org.openrewrite.java.spring.framework;

import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.Issue;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.java;

@SuppressWarnings("MethodMayBeStatic")
class BeanMethodsNotPublicTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new BeanMethodsNotPublic())
          .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(), "spring-context-5.+"));
    }

    @DocumentExample
    @Test
    void removePublicModifierFromBeanMethods() {
        //language=java
        rewriteRun(
          java(
            """
              package a.b.c;
              public class DataSource {}
              """
          ),
          java(
            """
              import a.b.c.DataSource;
              import org.springframework.context.annotation.Bean;
              import org.springframework.context.annotation.Primary;

              public class DatabaseConfiguration {

                  // primary comments
                  @Primary
                  @Bean
                  public DataSource dataSource() {
                      return new DataSource();
                  }

                  @Bean // comments
                  public final DataSource dataSource2() {
                      return new DataSource();
                  }

                  @Bean
                  // comments
                  public static DataSource dataSource3() {
                      return new DataSource();
                  }
              }
              """,
            """
              import a.b.c.DataSource;
              import org.springframework.context.annotation.Bean;
              import org.springframework.context.annotation.Primary;

              public class DatabaseConfiguration {

                  // primary comments
                  @Primary
                  @Bean
                  DataSource dataSource() {
                      return new DataSource();
                  }

                  @Bean // comments
                  final DataSource dataSource2() {
                      return new DataSource();
                  }

                  @Bean
                  // comments
                  static DataSource dataSource3() {
                      return new DataSource();
                  }
              }
              """
          )
        );
    }

    @Test
    void keepPublicWhereAnotherPackageUsesTheMethod() {
        //language=java
        rewriteRun(
          java(
            """
              package a;

              import org.springframework.context.annotation.Bean;

              public class Beans {
                  @Bean
                  public Object called(String name) {
                      return new Object();
                  }

                  @Bean
                  public Object called() {
                      return new Object();
                  }

                  @Bean
                  public Object referenced() {
                      return new Object();
                  }

                  @Bean
                  public Object overridden() {
                      return new Object();
                  }

                  @Bean
                  public Object samePackage() {
                      return new Object();
                  }
              }
              """,
            """
              package a;

              import org.springframework.context.annotation.Bean;

              public class Beans {
                  @Bean
                  public Object called(String name) {
                      return new Object();
                  }

                  @Bean
                  Object called() {
                      return new Object();
                  }

                  @Bean
                  public Object referenced() {
                      return new Object();
                  }

                  @Bean
                  public Object overridden() {
                      return new Object();
                  }

                  @Bean
                  Object samePackage() {
                      return new Object();
                  }
              }
              """
          ),
          java(
            """
              package a;

              class Neighbour {
                  Object o = new Beans().samePackage();
              }
              """
          ),
          java(
            """
              package b;

              import a.Beans;

              import java.util.function.Supplier;

              class Caller extends Beans {
                  Object o = new Beans().called("name");
                  Supplier<Object> s = new Beans()::referenced;

                  @Override
                  public Object overridden() {
                      return "b";
                  }
              }
              """
          )
        );
    }

    @Test
    void keepPublicWhereAnotherPackageCallsAGenericMethod() {
        //language=java
        rewriteRun(
          java(
            """
              package a;

              import org.springframework.context.annotation.Bean;

              public class Beans<T> {
                  @Bean
                  public Object ofClassVariable(T t) {
                      return t;
                  }

                  @Bean
                  public <U> U ofMethodVariable(U u) {
                      return u;
                  }
              }
              """
          ),
          java(
            """
              package b;

              import a.Beans;

              class Caller {
                  Object a = new Beans<Integer>().ofClassVariable(1);
                  String b = new Beans<Integer>().ofMethodVariable("b");
              }
              """
          )
        );
    }

    @Test
    void keepPublicWhereAnotherPackageImportsTheMethodOrPassesItOn() {
        //language=java
        rewriteRun(
          java(
            """
              package a;

              import org.springframework.context.annotation.Bean;

              public class Beans {
                  @Bean
                  public Object inherited() {
                      return new Object();
                  }
              }
              """
          ),
          java(
            """
              package a;

              import org.springframework.context.annotation.Bean;

              public class StaticBeans {
                  @Bean
                  public static Object imported() {
                      return new Object();
                  }
              }
              """
          ),
          java(
            """
              package b;

              import static a.StaticBeans.imported;

              public class Sub extends a.Beans {
              }
              """
          ),
          java(
            """
              package a;

              class Caller {
                  Object o = new b.Sub().inherited();
              }
              """
          )
        );
    }

    @Test
    void keepPublicWhereASubclassImplementsAnInterfaceWithTheMethod() {
        //language=java
        rewriteRun(
          java(
            """
              import org.springframework.context.annotation.Bean;

              class Base {
                  @Bean
                  public Object fromInterface() {
                      return new Object();
                  }
              }

              interface Source {
                  Object fromInterface();
              }

              class Sub extends Base implements Source {
              }
              """
          )
        );
    }

    @Test
    void keepPublicWhereAStaticMethodHidesAnother() {
        //language=java
        rewriteRun(
          java(
            """
              import org.springframework.context.annotation.Bean;

              class Base {
                  public static Object hidden() {
                      return new Object();
                  }
              }

              class Sub extends Base {
                  @Bean
                  public static Object hidden() {
                      return "sub";
                  }
              }
              """
          )
        );
    }

    @Test
    void keepPublicOnRecordAccessor() {
        //language=java
        rewriteRun(
          java(
            """
              import org.springframework.context.annotation.Bean;

              record Config(String name) {
                  @Bean
                  public String name() {
                      return name;
                  }

                  @Bean
                  public Object other() {
                      return new Object();
                  }
              }
              """,
            """
              import org.springframework.context.annotation.Bean;

              record Config(String name) {
                  @Bean
                  public String name() {
                      return name;
                  }

                  @Bean
                  Object other() {
                      return new Object();
                  }
              }
              """
          )
        );
    }

    @Issue("https://github.com/openrewrite/rewrite-spring/issues/70")
    @Test
    void leaveOverridesUnchanged() {
        //language=java
        rewriteRun(
          java(
            """
              interface A {
                  void a();
              }
              """
          ),
          java(
            """
              class B {
                  public void b() {}
              }
              """
          ),
          java(
            """
              import org.springframework.context.annotation.Bean;

              public class PublicBeans extends B implements A {
                  @Bean
                  public void a() {}

                  @Bean
                  public void b() {}
              }
              """
          )
        );
    }

    @Test
    void keepOtherAccessModifiers() {
        //language=java
        rewriteRun(
          java(
            """
              import org.springframework.context.annotation.Bean;

              public class Beans {
                  @Bean
                  protected Object a() {
                      return new Object();
                  }

                  @Bean
                  private static Object b() {
                      return new Object();
                  }
              }
              """
          )
        );
    }
}
