/*
 * Copyright 2026 the original author or authors.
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
package org.openrewrite.java.spring.boot3;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.Tree;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.marker.JavaSourceSet;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import java.util.List;
import java.util.Map;

import static org.openrewrite.java.Assertions.java;
import static org.openrewrite.properties.Assertions.properties;
import static org.openrewrite.yaml.Assertions.yaml;

class PreserveHibernate5IdGenerationTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new PreserveHibernate5IdGeneration())
          .parser(JavaParser.fromJavaVersion()
            .classpathFromResources(new InMemoryExecutionContext(), "javax.persistence-api"))
          .allSources(s -> s.markers(new JavaSourceSet(Tree.randomId(), "main", List.of(), Map.of())));
    }

    //language=java
    private static final String EMPLOYEE = """
      import javax.persistence.Entity;
      import javax.persistence.GeneratedValue;
      import javax.persistence.Id;

      @Entity
      class Employee {
          private @Id @GeneratedValue Long id;
      }
      """;

    @DocumentExample
    @Test
    void keepsSharedSequenceByDefault() {
        rewriteRun(
          java(EMPLOYEE),
          properties(
            """
              spring.data.rest.base-path=/api
              """,
            """
              spring.data.rest.base-path=/api
              # Keep the single hibernate_sequence with an increment of 1 that Hibernate 5 used
              spring.jpa.properties.hibernate.id.db_structure_naming_strategy=legacy
              """,
            s -> s.path("src/main/resources/application.properties")
          )
        );
    }

    @Test
    void keepsSharedSequenceInYaml() {
        rewriteRun(
          java(
            """
              import javax.persistence.Entity;
              import javax.persistence.GeneratedValue;
              import javax.persistence.GenerationType;
              import javax.persistence.Id;

              @Entity
              class Employee {
                  @Id
                  @GeneratedValue(strategy = GenerationType.SEQUENCE)
                  private Long id;
              }
              """
          ),
          yaml(
            """
              spring:
                jpa:
                  properties:
                    hibernate:
                      dialect: org.hibernate.dialect.PostgreSQL95Dialect
              """,
            """
              spring:
                jpa:
                  properties:
                    hibernate:
                      dialect: org.hibernate.dialect.PostgreSQL95Dialect
                      id:
                        # Keep the single hibernate_sequence with an increment of 1 that Hibernate 5 used
                        db_structure_naming_strategy: legacy
              """,
            s -> s.path("src/main/resources/application.yml")
          )
        );
    }

    @Test
    void identityWhereNewGeneratorMappingsWereOffOnMariaDb() {
        rewriteRun(
          java(
            """
              import javax.persistence.Entity;
              import javax.persistence.GeneratedValue;
              import javax.persistence.GenerationType;
              import javax.persistence.Id;

              @Entity
              class UserLike {
                  @Id
                  @GeneratedValue(strategy=GenerationType.AUTO)
                  private Long id;
              }
              """,
            """
              import javax.persistence.Entity;
              import javax.persistence.GeneratedValue;
              import javax.persistence.GenerationType;
              import javax.persistence.Id;

              @Entity
              class UserLike {
                  @Id
                  @GeneratedValue(strategy=GenerationType.IDENTITY)
                  private Long id;
              }
              """
          ),
          java(
            """
              import javax.persistence.Entity;
              import javax.persistence.GeneratedValue;
              import javax.persistence.Id;

              @Entity
              class UserHide {
                  @Id
                  @GeneratedValue
                  private Long id;
              }
              """,
            """
              import javax.persistence.Entity;
              import javax.persistence.GeneratedValue;
              import javax.persistence.GenerationType;
              import javax.persistence.Id;

              @Entity
              class UserHide {
                  @Id
                  @GeneratedValue(strategy = GenerationType.IDENTITY)
                  private Long id;
              }
              """
          ),
          properties(
            """
              spring.datasource.url=jdbc:p6spy:mariadb://postgres-host:3306/alovoa
              spring.jpa.hibernate.use-new-id-generator-mappings=false
              """,
            s -> s.path("src/main/resources/application.properties")
          )
        );
    }

    @Test
    void identityEvenWhereNamingStrategyIsAlreadyLegacy() {
        rewriteRun(
          java(
            """
              import javax.persistence.Entity;
              import javax.persistence.GeneratedValue;
              import javax.persistence.GenerationType;
              import javax.persistence.Id;

              @Entity
              class UserDates {
                  @Id
                  @GeneratedValue(strategy = GenerationType.AUTO)
                  private Long id;
              }
              """,
            """
              import javax.persistence.Entity;
              import javax.persistence.GeneratedValue;
              import javax.persistence.GenerationType;
              import javax.persistence.Id;

              @Entity
              class UserDates {
                  @Id
                  @GeneratedValue(strategy = GenerationType.IDENTITY)
                  private Long id;
              }
              """
          ),
          properties(
            """
              spring.jpa.database-platform=org.hibernate.dialect.MariaDB103Dialect
              spring.jpa.properties.hibernate.id.db_structure_naming_strategy=legacy
              spring.jpa.hibernate.use-new-id-generator-mappings=false
              """,
            s -> s.path("src/main/resources/application.properties")
          )
        );
    }

    @Test
    void sharedSequenceWhereNewGeneratorMappingsWereOffOnPostgreSql() {
        rewriteRun(
          java(EMPLOYEE),
          properties(
            """
              spring.datasource.url=jdbc:postgresql://localhost:5432/app
              spring.jpa.hibernate.use-new-id-generator-mappings=false
              """,
            """
              spring.datasource.url=jdbc:postgresql://localhost:5432/app
              spring.jpa.hibernate.use-new-id-generator-mappings=false
              # Keep the single hibernate_sequence with an increment of 1 that Hibernate 5 used
              spring.jpa.properties.hibernate.id.db_structure_naming_strategy=legacy
              """,
            s -> s.path("src/main/resources/application.properties")
          )
        );
    }

    @Nested
    class NoChange {
        @Test
        void identityAndNamedGenerators() {
            rewriteRun(
              java(
                """
                  import javax.persistence.Entity;
                  import javax.persistence.GeneratedValue;
                  import javax.persistence.GenerationType;
                  import javax.persistence.Id;
                  import javax.persistence.SequenceGenerator;

                  @Entity
                  class Poll {
                      @Id
                      @GeneratedValue(strategy = GenerationType.IDENTITY)
                      private Long id;
                  }

                  @Entity
                  class Vote {
                      @Id
                      @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "vote_seq")
                      @SequenceGenerator(name = "vote_seq", sequenceName = "vote_seq")
                      private Long id;
                  }
                  """
              ),
              properties(
                "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MySQL5InnoDBDialect\n",
                s -> s.path("src/main/resources/application.properties")
              )
            );
        }

        @Test
        void uuidId() {
            rewriteRun(
              java(
                """
                  import javax.persistence.Entity;
                  import javax.persistence.GeneratedValue;
                  import javax.persistence.Id;
                  import java.util.UUID;

                  @Entity
                  class Token {
                      @Id
                      @GeneratedValue
                      private UUID id;
                  }
                  """
              ),
              properties(
                "spring.application.name=app\n",
                s -> s.path("src/main/resources/application.properties")
              )
            );
        }

        @Test
        void namingStrategyAlreadyChosen() {
            rewriteRun(
              java(EMPLOYEE),
              properties(
                "spring.jpa.properties.hibernate.id.db_structure_naming_strategy=standard\n",
                s -> s.path("src/main/resources/application.properties")
              )
            );
        }

        @Test
        void newGeneratorMappingsOffOnUnknownDatabase() {
            rewriteRun(
              java(EMPLOYEE),
              properties(
                "spring.jpa.hibernate.use-new-id-generator-mappings=false\n",
                s -> s.path("src/main/resources/application.properties")
              )
            );
        }

        @Test
        void testConfiguration() {
            rewriteRun(
              java(EMPLOYEE),
              properties(
                "spring.datasource.url=jdbc:h2:mem:test\n",
                s -> s.path("src/test/resources/application.properties")
              )
            );
        }
    }
}
