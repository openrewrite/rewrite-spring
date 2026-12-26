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
import org.openrewrite.test.TypeValidation;

import static org.openrewrite.java.Assertions.java;

class MigrateJobParameterTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(),
                "spring-batch-core-4.3.+",
                "spring-batch-infrastructure-4.3.10",
                "spring-beans-4.3.+"))
                .recipe(new MigrateJobParameter());
    }

    @DocumentExample
    @Test
    void addClassArguments() {
        //language=java
        rewriteRun(
                // The input's `new JobParameter(new Integer[]{1})` has no constructor type
                spec -> spec.typeValidationOptions(TypeValidation.all().constructorInvocations(false)),
                java(
                        """
                                import org.springframework.batch.core.JobParameter;
                                import org.springframework.batch.core.JobParameters;
                                import java.util.Date;
                                import java.util.Map;

                                public class Foo {

                                    public void foo1() throws Exception {
                                        JobParameters jobParameters = new JobParameters(Map.of(
                                                "inputFile", new JobParameter("TEST_INPUT_FILE"),
                                                "emailId", new JobParameter(new Date()),
                                                "pgpKey", new JobParameter(new Integer[]{1})
                                        ));
                                    }

                                }
                                """,
                        """
                                import org.springframework.batch.core.JobParameter;
                                import org.springframework.batch.core.JobParameters;
                                import java.util.Date;
                                import java.util.Map;

                                public class Foo {

                                    public void foo1() throws Exception {
                                        JobParameters jobParameters = new JobParameters(Map.of(
                                                "inputFile", new JobParameter<>("TEST_INPUT_FILE", String.class),
                                                "emailId", new JobParameter<>(new Date(), Date.class),
                                                "pgpKey", new JobParameter<>(new Integer[]{1}, java.lang.Integer[].class)
                                        ));
                                    }

                                }
                                """
                )
        );
    }

    @Test
    void addStringClassArguments() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.batch.core.JobParameter;
                                import org.springframework.batch.core.JobParameters;
                                import java.util.Date;
                                import java.util.Map;
                                import java.util.HashMap;
                                import java.util.UUID;
                                public class Foo {

                                    public void foo1() throws Exception {
                                        String from = UUID.randomUUID().toString();
                                        Map<String, JobParameter> parameters = new HashMap<>();
                                        parameters.put("sellerId", new JobParameter(from));
                                        parameters.put("smtpHost", new JobParameter("localhost"));

                                        JobParameters jobParameters = new JobParameters(parameters);
                                    }

                                }
                                """,
                        """
                                import org.springframework.batch.core.JobParameter;
                                import org.springframework.batch.core.JobParameters;
                                import java.util.Date;
                                import java.util.Map;
                                import java.util.HashMap;
                                import java.util.UUID;
                                public class Foo {

                                    public void foo1() throws Exception {
                                        String from = UUID.randomUUID().toString();
                                        Map<String, JobParameter<?>> parameters = new HashMap<>();
                                        parameters.put("sellerId", new JobParameter<>(from, String.class));
                                        parameters.put("smtpHost", new JobParameter<>("localhost", String.class));

                                        JobParameters jobParameters = new JobParameters(parameters);
                                    }

                                }
                                """
                )
        );
    }

    @Test
    void addGenericTypeToVariable() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.batch.core.JobParameter;
                                import org.springframework.batch.core.JobParameters;
                                import java.util.Date;
                                import java.util.HashMap;
                                import java.util.Map;
                                import java.util.UUID;
                                public class Foo {

                                    public void foo1() throws Exception {
                                        final HashMap<String, JobParameter> paramMap = new HashMap<String, JobParameter>() {{
                                                    put("Target", new JobParameter("JOB_NAME"));
                                        }};
                                    }

                                }
                                """,
                        """
                                import org.springframework.batch.core.JobParameter;
                                import org.springframework.batch.core.JobParameters;
                                import java.util.Date;
                                import java.util.HashMap;
                                import java.util.Map;
                                import java.util.UUID;
                                public class Foo {

                                    public void foo1() throws Exception {
                                        final Map<String, JobParameter<?>> paramMap = new HashMap<>() {{
                                                    put("Target", new JobParameter<>("JOB_NAME", String.class));
                                        }};
                                    }

                                }
                                """
                )
        );
    }

    @Test
    void addTypeToReturn() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.batch.core.JobParameter;
                                import org.springframework.batch.core.JobParameters;
                                import java.util.Date;
                                import java.util.Map;
                                import java.util.HashMap;
                                import java.util.UUID;
                                public class Foo {

                                    public Map<String, JobParameter> foo1(String carrier, String dirLocation) {
                                        Map<String, JobParameter> parameters = new HashMap<>();
                                        parameters.put("ARG_CARRIER", new JobParameter(carrier));
                                        parameters.put("ARG_DIRECTORY_LOCATION", new JobParameter(dirLocation));
                                        return parameters;
                                    }

                                }
                                """,
                        """
                                import org.springframework.batch.core.JobParameter;
                                import org.springframework.batch.core.JobParameters;
                                import java.util.Date;
                                import java.util.Map;
                                import java.util.HashMap;
                                import java.util.UUID;
                                public class Foo {

                                    public Map<String, JobParameter<?>> foo1(String carrier, String dirLocation) {
                                        Map<String, JobParameter<?>> parameters = new HashMap<>();
                                        parameters.put("ARG_CARRIER", new JobParameter<>(carrier, String.class));
                                        parameters.put("ARG_DIRECTORY_LOCATION", new JobParameter<>(dirLocation, String.class));
                                        return parameters;
                                    }

                                }
                                """
                )
        );
    }

    @Test
    void importClassOfFullyQualifiedArgument() {
        //language=java
        rewriteRun(
                java(
                        """
                                import org.springframework.batch.core.JobParameter;

                                class Foo {
                                    JobParameter foo() {
                                        return new JobParameter(new java.util.Date());
                                    }
                                }
                                """,
                        """
                                import org.springframework.batch.core.JobParameter;

                                import java.util.Date;

                                class Foo {
                                    JobParameter foo() {
                                        return new JobParameter<>(new Date(), Date.class);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void removesExplicitTypeArgumentsFromMapOf() {
        //language=java
        rewriteRun(
                java(
                        """
                                import java.util.Map;
                                import org.springframework.batch.core.JobParameter;

                                class Foo {
                                    void foo() {
                                        Map<String, JobParameter> parameters = Map.<String, JobParameter>of("a", new JobParameter("x"));
                                    }
                                }
                                """,
                        """
                                import java.util.Map;
                                import org.springframework.batch.core.JobParameter;

                                class Foo {
                                    void foo() {
                                        Map<String, JobParameter<?>> parameters = Map.of("a", new JobParameter<>("x", String.class));
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void doNotTouchUnrelatedMock() {
        //language=java
        rewriteRun(
                java(
                        """
                                import java.util.Map;
                                import org.springframework.batch.core.JobParameter;

                                class Foo {
                                    void foo() {
                                        Map<String, String> labels = Map.<String, String>of("a", "b");
                                        JobParameter unused = null;
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void doNotChangeUnrelatedNestedMapConstruction() {
        //language=java
        rewriteRun(
                java(
                        """
                                import java.util.HashMap;
                                import java.util.Map;
                                import org.springframework.batch.core.JobParameter;

                                class Foo {
                                    <T> T pick(Map<String, String> source) {
                                        return null;
                                    }

                                    void foo() {
                                        Map<String, JobParameter> parameters = pick(new HashMap<String, String>());
                                    }
                                }
                                """,
                        """
                                import java.util.HashMap;
                                import java.util.Map;
                                import org.springframework.batch.core.JobParameter;

                                class Foo {
                                    <T> T pick(Map<String, String> source) {
                                        return null;
                                    }

                                    void foo() {
                                        Map<String, JobParameter<?>> parameters = pick(new HashMap<String, String>());
                                    }
                                }
                                """
                )
        );
    }
}
