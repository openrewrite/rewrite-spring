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
package org.openrewrite.java.spring.util.concurrent;

import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeQualityValidation;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;
import org.openrewrite.test.TypeValidation;

import static org.openrewrite.java.Assertions.java;

class ListenableToCompletableFutureTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new ListenableToCompletableFuture())
                .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(), "spring-core-6", "spring-kafka-2.9"));
    }

    @DocumentExample
    @Test
    void addListenableFutureCallback() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.util.concurrent.ListenableFuture;
                                import org.springframework.util.concurrent.ListenableFutureCallback;
                                class A {
                                    void test(ListenableFuture<String> future) {
                                        future.addCallback(new ListenableFutureCallback<String>() {
                                            @Override
                                            public void onSuccess(String result) {
                                                System.out.println(result);
                                            }

                                            @Override
                                            public void onFailure(Throwable ex) {
                                                System.err.println(ex.getMessage());
                                            }
                                        });
                                    }
                                }
                                """,
                        """
                                import java.util.concurrent.CompletableFuture;

                                class A {
                                    void test(CompletableFuture<String> future) {
                                        future.whenComplete((String result, Throwable ex) -> {
                                            if (ex == null) {
                                                System.out.println(result);
                                            } else {
                                                System.err.println(ex.getMessage());
                                            }
                                        });
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void addListenableFutureCallbackWithLocalField() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.util.concurrent.ListenableFuture;
                                import org.springframework.util.concurrent.ListenableFutureCallback;
                                class A {
                                    void test(ListenableFuture<String> future) {
                                        future.addCallback(new ListenableFutureCallback<String>() {

                                            private final String field = "value";

                                            @Override
                                            public void onSuccess(String result) {
                                                System.out.println(result);
                                            }

                                            @Override
                                            public void onFailure(Throwable ex) {
                                                System.err.println(ex.getMessage());
                                            }
                                        });
                                    }
                                }
                                """,
                        """
                                import java.util.concurrent.CompletableFuture;
                                import java.util.function.BiConsumer;

                                class A {
                                    void test(CompletableFuture<String> future) {
                                        future.whenComplete(new BiConsumer<String, Throwable>() {

                                            private final String field = "value";

                                            @Override
                                            public void accept(String result, Throwable ex) {
                                                if (ex == null) {
                                                    System.out.println(result);
                                                } else {
                                                    System.err.println(ex.getMessage());
                                                }
                                            }
                                        });
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void addListenableFutureCallbackFromClass() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.util.concurrent.ListenableFutureCallback;

                                class MyCallback implements ListenableFutureCallback<String> {
                                    @Override
                                    public void onSuccess(String result) {
                                        System.out.println(result);
                                    }

                                    @Override
                                    public void onFailure(Throwable ex) {
                                        System.err.println(ex.getMessage());
                                    }
                                }
                                """,
                        """
                                import java.util.function.BiConsumer;

                                class MyCallback implements BiConsumer<String, Throwable> {
                                    @Override
                                    public void accept(String result, Throwable ex) {
                                        if (ex == null) {
                                            System.out.println(result);
                                        } else {
                                            System.err.println(ex.getMessage());
                                        }
                                    }
                                }
                                """
                ),
                java(
                        """
                                import org.springframework.util.concurrent.ListenableFuture;
                                import org.springframework.util.concurrent.ListenableFutureCallback;
                                class A {
                                    void test(ListenableFuture<String> future) {
                                        future.addCallback(new MyCallback());
                                    }
                                }
                                """,
                        """
                                import org.springframework.util.concurrent.ListenableFutureCallback;

                                import java.util.concurrent.CompletableFuture;

                                class A {
                                    void test(CompletableFuture<String> future) {
                                        future.whenComplete(new MyCallback());
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void addSuccessFailureCallback() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.util.concurrent.ListenableFuture;
                                class A {
                                    void test(ListenableFuture<String> future) {
                                        future.addCallback(
                                            System.out::println,
                                            ex -> System.err.println(ex.getMessage()));
                                    }
                                }
                                """,
                        """
                                import java.util.concurrent.CompletableFuture;

                                class A {
                                    void test(CompletableFuture<String> future) {
                                        future.whenComplete((x, ex) -> {
                                            if (ex == null) {
                                                System.out.println(x);
                                            } else {
                                                System.err.println(ex.getMessage());
                                            }
                                        });
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void addSuccessFailureCallbackWithBlock() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.util.concurrent.ListenableFuture;
                                class A {
                                    void test(ListenableFuture<String> future) {
                                        future.addCallback(
                                            string -> {
                                                System.out.print("success: ");
                                                System.out.println(string);
                                            },
                                            ex -> System.err.println(ex.getMessage()));
                                    }
                                }
                                """,
                        """
                                import java.util.concurrent.CompletableFuture;

                                class A {
                                    void test(CompletableFuture<String> future) {
                                        future.whenComplete((string, ex) -> {
                                            if (ex == null) {
                                                System.out.print("success: ");
                                                System.out.println(string);
                                            } else {
                                                System.err.println(ex.getMessage());
                                            }
                                        });
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void leaveFileUnchangedWhenSuccessFailureCallbackCannotBeConverted() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.util.concurrent.ListenableFuture;
                                import org.springframework.util.concurrent.SuccessCallback;
                                import org.springframework.util.concurrent.FailureCallback;
                                class A {
                                    void test(ListenableFuture<String> future, SuccessCallback<String> successCallback, FailureCallback failureCallback) {
                                        future.addCallback(
                                            successCallback != null ? result -> successCallback.onSuccess(result) : null,
                                            failureCallback != null ? ex -> failureCallback.onFailure(ex) : null);
                                        future.addCallback(
                                            System.out::println,
                                            ex -> System.err.println(ex.getMessage()));
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void replacesListenableFutureReturnTypeInInterface() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.util.concurrent.ListenableFuture;

                                public interface CustomerDao {
                                    ListenableFuture<String> findCustomerById(String id);
                                }
                                """,
                        """
                                import java.util.concurrent.CompletableFuture;

                                public interface CustomerDao {
                                    CompletableFuture<String> findCustomerById(String id);
                                }
                                """
                )
        );
    }

    @Test
    void addSuccessFailureCallbackWithTypeCast() {
        //language=java
        rewriteRun(
                spec -> spec
                        // Method invocations in the input have no method type, and the output's lambda parameter `ex` has no type.
                        .typeValidationOptions(TypeValidation.all().methodInvocations(false))
                        .recipeQualityValidation(RecipeQualityValidation.all().types(TypeValidation.all().identifiers(false))),
                java(
                        """
                                import org.springframework.util.concurrent.ListenableFuture;
                                import org.springframework.kafka.core.KafkaFailureCallback;

                                class Example {
                                    void test(ListenableFuture<String> future) {
                                        future.addCallback(
                                            string -> {
                                                System.out.print("success: ");
                                                System.out.println(string);
                                            },
                                            (KafkaFailureCallback<Integer, String>) ex -> {
                                                System.out.println(ex.getFailedProducerRecord());
                                            });
                                    }
                                }
                                """,
                        """
                                import org.springframework.kafka.core.KafkaProducerException;

                                import java.util.concurrent.CompletableFuture;

                                class Example {
                                    void test(CompletableFuture<String> future) {
                                        future.whenComplete((string, ex) -> {
                                            if (ex == null) {
                                                System.out.print("success: ");
                                                System.out.println(string);
                                            } else {
                                                System.out.println(((KafkaProducerException) ex).getFailedProducerRecord());
                                            }
                                        });
                                    }
                                }
                                """
                )
        );
    }
}
