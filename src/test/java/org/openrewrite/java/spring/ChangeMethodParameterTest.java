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

import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.test.RewriteTest;
import org.openrewrite.test.SourceSpec;

import static org.assertj.core.api.Assertions.assertThat;
import static org.openrewrite.java.Assertions.java;

class ChangeMethodParameterTest implements RewriteTest {

    @DocumentExample
    @Test
    void primitive() {
        rewriteRun(
                spec -> spec.recipe(new ChangeMethodParameter("foo.Foo#bar(..)", "long", 0)),
                //language=java
                java(
                        """
                                package foo;
                                class Foo {
                                    void bar(int i) {
                                    }
                                }
                                """,
                        """
                                package foo;
                                class Foo {
                                    void bar(long i) {
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void indexLargeThanZero() {
        rewriteRun(
                spec -> spec.recipe(new ChangeMethodParameter("foo.Foo#bar(..)", "long", 1)),
                //language=java
                java(
                        """
                                package foo;
                                class Foo {
                                    void bar(int i, int j) {
                                    }
                                }
                                """,
                        """
                                package foo;
                                class Foo {
                                    void bar(int i, long j) {
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void sameType() {
        rewriteRun(
                spec -> spec.recipe(new ChangeMethodParameter("foo.Foo#bar(..)", "int", 0)),
                //language=java
                java(
                        """
                                package foo;
                                class Foo {
                                    void bar(int i) {
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void notExistsIndex() {
        rewriteRun(
                spec -> spec.recipe(new ChangeMethodParameter("foo.Foo#bar(..)", "int", 1)),
                //language=java
                java(
                        """
                                package foo;
                                class Foo {
                                    void bar(int i) {
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void methodNotMatch() {
        rewriteRun(
                spec -> spec.recipe(new ChangeMethodParameter("foo.Foo#bar(..)", "long", 0)),
                //language=java
                java(
                        """
                                package foo;
                                class Foo {
                                    void bar(int i) {
                                    }
                                }
                                """,
                        """
                                package foo;
                                class Foo {
                                    void bar(long i) {
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void typePattern() {
        rewriteRun(
                spec -> spec.recipe(new ChangeMethodParameter("*..*#bar(..)", "long", 0)),
                //language=java
                java(
                        """
                                package foo;
                                class Foo {
                                    void bar(int i) {
                                    }
                                }
                                """,
                        """
                                package foo;
                                class Foo {
                                    void bar(long i) {
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void primitiveArray() {
        rewriteRun(
                spec -> spec.recipe(new ChangeMethodParameter("foo.Foo#bar(..)", "int[]", 0)),
                //language=java
                java(
                        """
                                package foo;
                                class Foo {
                                    void bar(int i) {
                                    }
                                }
                                """,
                        """
                                package foo;
                                class Foo {
                                    void bar(int[] i) {
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void parameterized() {
        rewriteRun(
                spec -> spec.recipe(new ChangeMethodParameter("foo.Foo#bar(..)", "java.util.List<java.util.regex.Pattern>", 0)),
                //language=java
                java(
                        """
                                package foo;
                                class Foo {
                                    void bar(int i) {
                                    }
                                }
                                """,
                        """
                                package foo;

                                import java.util.List;
                                import java.util.regex.Pattern;

                                class Foo {
                                    void bar(List<Pattern> i) {
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void wildcard() {
        rewriteRun(
                spec -> spec.recipe(new ChangeMethodParameter("foo.Foo#bar(..)", "java.util.List<?>", 0)),
                //language=java
                java(
                        """
                                package foo;
                                class Foo {
                                    void bar(int i) {
                                    }
                                }
                                """,
                        """
                                package foo;

                                import java.util.List;

                                class Foo {
                                    void bar(List<?> i) {
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void wildcardExtends() {
        rewriteRun(
                spec -> spec.recipe(new ChangeMethodParameter("foo.Foo#bar(..)", "java.util.List<? extends Object>", 0)),
                //language=java
                java(
                        """
                                package foo;
                                class Foo {
                                    void bar(int i) {
                                    }
                                }
                                """,
                        """
                                package foo;

                                import java.util.List;

                                class Foo {
                                    void bar(List<? extends Object> i) {
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void string() {
        rewriteRun(
                spec -> spec.recipe(new ChangeMethodParameter("foo.Foo#bar(..)", "String", 0)),
                //language=java
                java(
                        """
                                package foo;
                                class Foo {
                                    void bar(int j) {
                                    }

                                    void bar(int i) {
                                    }

                                    void bar(int i, int j) {
                                    }
                                }
                                """,
                        """
                                package foo;
                                class Foo {
                                    void bar(String j) {
                                    }

                                    void bar(String i) {
                                    }

                                    void bar(String i, int j) {
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void first() {
        rewriteRun(
                spec -> spec.recipe(new ChangeMethodParameter("foo.Foo#bar(..)", "long", 0)),
                //language=java
                java(
                        """
                                package foo;
                                class Foo {
                                    void bar(int i) {
                                    }

                                    void bar(int i, int j) {
                                    }
                                }
                                """,
                        """
                                package foo;
                                class Foo {
                                    void bar(long i) {
                                    }

                                    void bar(long i, int j) {
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void qualified() {
        rewriteRun(
                spec -> spec.recipe(new ChangeMethodParameter("foo.Foo#bar(..)", "java.util.regex.Pattern", 0)),
                //language=java
                java(
                        """
                                package foo;
                                class Foo {
                                    void bar(int i) {
                                    }
                                    void bar(int i, int j) {
                                    }
                                }
                                """,
                        """
                                package foo;

                                import java.util.regex.Pattern;

                                class Foo {
                                    void bar(Pattern i) {
                                    }

                                    void bar(Pattern i, int j) {
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void object() {
        rewriteRun(
                spec -> spec.recipe(new ChangeMethodParameter("foo.Foo#bar(..)", "Object", 0)),
                //language=java
                java(
                        """
                                package foo;
                                class Foo {
                                    void bar(int i) {
                                    }
                                }
                                """,
                        """
                                package foo;
                                class Foo {
                                    void bar(Object i) {
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void fromInterface() {
        rewriteRun(
                spec -> spec.recipe(new ChangeMethodParameter("b.B#m(String, String)", "long", 0)),
                //language=java
                java(
                        """
                                package b;
                                public interface B {
                                    boolean m(String i);

                                    boolean m(String i, String j);
                                }
                                """,
                        """
                                package b;
                                public interface B {
                                    boolean m(String i);

                                    boolean m(long i, String j);
                                }
                                """
                ),
                //language=java
                java(
                        """
                                package foo;
                                import b.*;

                                class Foo implements B {
                                    @Override
                                    public boolean m(String i) {
                                        return true;
                                    }

                                    @Override
                                    public boolean m(String i, String j) {
                                        return true;
                                    }
                                }
                                """,
                        """
                                package foo;
                                import b.*;

                                class Foo implements B {
                                    @Override
                                    public boolean m(String i) {
                                        return true;
                                    }

                                    @Override
                                    public boolean m(long i, String j) {
                                        return true;
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void cleansUpImport() {
        rewriteRun(
                spec -> spec.recipe(new ChangeMethodParameter("A#method(y.X)", "Object", 0)),
                //language=java
                java(
                        """
                                package y;
                                public class X {}
                                """,
                        SourceSpec::skip
                ),
                //language=java
                java(
                        """
                                import y.X;
                                class A {
                                    void method(X x) {}
                                }
                                """,
                        """
                                class A {
                                    void method(Object x) {}
                                }
                                """
                )
        );
    }

    @Test
    void leavesImportIfStillUsed() {
        rewriteRun(
                spec -> spec.recipe(new ChangeMethodParameter("A#method(y.X, y.X)", "Object", 0)),
                //language=java
                java(
                        """
                                package y;
                                public class X {}
                                """,
                        SourceSpec::skip
                ),
                //language=java
                java(
                        """
                                import y.X;
                                class A {
                                    void method(X x, X z) {}
                                }
                                """,
                        """
                                import y.X;
                                class A {
                                    void method(Object x, X z) {}
                                }
                                """
                )
        );
    }

    @Test
    void methodTypeParameterTypesAreUpdated() {
        rewriteRun(
                spec -> spec.recipe(new ChangeMethodParameter("foo.Foo#bar(..)", "long", 1)),
                //language=java
                java(
                        """
                                package foo;
                                class Foo {
                                    void bar(String s, int i) {
                                    }
                                }
                                """,
                        """
                                package foo;
                                class Foo {
                                    void bar(String s, long i) {
                                    }
                                }
                                """,
                        spec -> spec.afterRecipe(cu -> {
                            var bar = (J.MethodDeclaration) cu.getClasses().getFirst().getBody().getStatements().getFirst();
                            assertThat(bar.getMethodType().getParameterTypes())
                                    .containsExactly(JavaType.ShallowClass.build("java.lang.String"), JavaType.Primitive.Long);
                            var parameter = (J.VariableDeclarations) bar.getParameters().get(1);
                            assertThat(parameter.getVariables().getFirst().getName().getFieldType().getOwner()).isSameAs(bar.getMethodType());
                        })
                )
        );
    }
}
