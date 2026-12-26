/*
 * Copyright 2025 the original author or authors.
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
package org.openrewrite.java.spring.batch;

import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.java;

class MigrateMethodAnnotatedByBatchAPITest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(),
                "spring-batch-core-4.3.+",
                "spring-batch-infrastructure-4.3.10",
                "spring-beans-4.3.+"))
                .recipe(new MigrateMethodAnnotatedByBatchAPI());
    }

    @DocumentExample
    @Test
    void migrateAllWriteAnnotatedMethods() {
        //language=java
        rewriteRun(
                java(
                        """
                                import java.util.List;
                                import org.springframework.batch.core.annotation.BeforeWrite;
                                import org.springframework.batch.core.annotation.AfterWrite;
                                import org.springframework.batch.core.annotation.OnWriteError;

                                public class ProfileUpdateWriter {

                                    @BeforeWrite
                                    public void beforeWrite(List<? extends List<String>> items) throws Exception {
                                        for (List<String> subList : items) {
                                            System.out.println(subList);
                                        }
                                    }

                                    @AfterWrite
                                    public void afterWrite(List<? extends List<String>> items) throws Exception {
                                        for (List<String> subList : items) {
                                            System.out.println(subList);
                                        }
                                    }

                                    @OnWriteError
                                    public void onWriteError(Exception e, List<?  extends List<String>> items) throws Exception {
                                      System.out.println("ItemWriteListener - onWriteError: " + e);
                                      for (List<String> subList : items) {
                                    	  System.out.println(subList);
                                      }
                                    }
                                }
                                """,
                        """
                                import java.util.List;
                                import org.springframework.batch.core.annotation.BeforeWrite;
                                import org.springframework.batch.core.annotation.AfterWrite;
                                import org.springframework.batch.core.annotation.OnWriteError;
                                import org.springframework.batch.item.Chunk;

                                public class ProfileUpdateWriter {

                                    @BeforeWrite
                                    public void beforeWrite(Chunk<? extends List<String>> chunk) throws Exception {
                                        List<? extends List<String>> items = chunk.getItems();
                                        for (List<String> subList : items) {
                                            System.out.println(subList);
                                        }
                                    }

                                    @AfterWrite
                                    public void afterWrite(Chunk<? extends List<String>> chunk) throws Exception {
                                        List<? extends List<String>> items = chunk.getItems();
                                        for (List<String> subList : items) {
                                            System.out.println(subList);
                                        }
                                    }

                                    @OnWriteError
                                    public void onWriteError(Exception e, Chunk<? extends List<String>> chunk) throws Exception {
                                        List<? extends List<String>> items = chunk.getItems();
                                        System.out.println("ItemWriteListener - onWriteError: " + e);
                                        for (List<String> subList : items) {
                                            System.out.println(subList);
                                        }
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void migrateOnWriteErrorAnnotatedMethod() {
        //language=java
        rewriteRun(
                java(
                        """
                                import java.util.List;
                                import org.springframework.batch.core.annotation.OnWriteError;

                                public class ProfileUpdateWriter {

                                    @OnWriteError
                                    public void onWriteError(Exception e, List<?  extends List<String>> items) throws Exception {
                                        System.out.println("ItemWriteListener - onWriteError items size: " + items.size());
                                        System.out.println("ItemWriteListener - onWriteError: " + e);
                                    }
                                }
                                """,
                        """
                                import java.util.List;
                                import org.springframework.batch.core.annotation.OnWriteError;
                                import org.springframework.batch.item.Chunk;

                                public class ProfileUpdateWriter {

                                    @OnWriteError
                                    public void onWriteError(Exception e, Chunk<? extends List<String>> chunk) throws Exception {
                                        List<? extends List<String>> items = chunk.getItems();
                                        System.out.println("ItemWriteListener - onWriteError items size: " + items.size());
                                        System.out.println("ItemWriteListener - onWriteError: " + e);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void avoidChunkNameClash() {
        //language=java
        rewriteRun(
                java(
                        """
                                import java.util.List;
                                import org.springframework.batch.core.annotation.BeforeWrite;

                                public class ProfileUpdateWriter {

                                    @BeforeWrite
                                    public void beforeWrite(List<String> items) {
                                        String chunk = "size: " + items.size();
                                        System.out.println(chunk);
                                    }
                                }
                                """,
                        """
                                import java.util.List;
                                import org.springframework.batch.core.annotation.BeforeWrite;
                                import org.springframework.batch.item.Chunk;

                                public class ProfileUpdateWriter {

                                    @BeforeWrite
                                    public void beforeWrite(Chunk<String> chunk1) {
                                        List<String> items = chunk1.getItems();
                                        String chunk = "size: " + items.size();
                                        System.out.println(chunk);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void migrateNoBodyAnnotatedMethods() {
        //language=java
        rewriteRun(
                java(
                        """
                                import java.util.List;
                                import org.springframework.batch.core.annotation.BeforeWrite;
                                import org.springframework.batch.core.annotation.AfterWrite;
                                import org.springframework.batch.core.annotation.OnWriteError;

                                public class ProfileUpdateWriter {

                                    @BeforeWrite
                                    public void beforeWrite(List<? extends List<String>> items);

                                    @AfterWrite
                                    public void afterWrite(List<? extends List<String>> items);

                                    @OnWriteError
                                    public void onWriteError(Exception e, List<?  extends List<String>> items);
                                }
                                """,
                        """
                                import java.util.List;
                                import org.springframework.batch.core.annotation.BeforeWrite;
                                import org.springframework.batch.core.annotation.AfterWrite;
                                import org.springframework.batch.core.annotation.OnWriteError;
                                import org.springframework.batch.item.Chunk;

                                public class ProfileUpdateWriter {

                                    @BeforeWrite
                                    public void beforeWrite(Chunk<? extends List<String>> chunk);

                                    @AfterWrite
                                    public void afterWrite(Chunk<? extends List<String>> chunk);

                                    @OnWriteError
                                    public void onWriteError(Exception e, Chunk<? extends List<String>> chunk);
                                }
                                """
                )
        );
    }

    @Test
    void alreadyMigratedMethodsIgnored() {
        rewriteRun(spec -> spec.parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(),
                        "spring-batch-core-5.1.+",
                        "spring-batch-infrastructure-5.1.+")),
                //language=java
                java(
                        """
                                import java.util.List;
                                import org.springframework.batch.core.annotation.BeforeWrite;
                                import org.springframework.batch.core.annotation.AfterWrite;
                                import org.springframework.batch.item.Chunk;

                                public class ProfileUpdateWriter {

                                    @BeforeWrite
                                    public void beforeWrite(Chunk<? extends List<String>> chunk) throws Exception {
                                        List<? extends List<String>> items = chunk.getItems();
                                        for (List<String> subList : items) {
                                            System.out.println(subList);
                                        }
                                    }

                                    @AfterWrite
                                    public void afterWrite(Chunk<? extends List<String>> chunk) throws Exception {
                                        List<? extends List<String>> items = chunk.getItems();
                                        for (List<String> subList : items) {
                                            System.out.println(subList);
                                        }
                                    }
                                }
                                """
                )
        );
    }
}
