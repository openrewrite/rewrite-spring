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
package org.openrewrite.java.spring.search;

import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.spring.table.ConfigurationPropertiesTable;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;
import org.openrewrite.test.TypeValidation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.openrewrite.PathUtils.separatorsToSystem;
import static org.openrewrite.java.Assertions.java;

class FindConfigurationPropertiesTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new FindConfigurationProperties())
          .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(), "spring-boot-2.7"));
    }

    @DocumentExample
    @Test
    void findConfigurationPropertiesWithValue() {
        rewriteRun(
          // The parser leaves the reference `PREFIX` to a constant of the annotated class, inside the annotation, without a type.
          spec -> spec.dataTable(ConfigurationPropertiesTable.Row.class, rows ->
              assertThat(rows).singleElement()
                .matches(row -> separatorsToSystem("test/MyProperties.java").equals(row.getSourcePath()))
                .matches(row -> "test.MyProperties".equals(row.getClassType()))
                .matches(row -> "my.service".equals(row.getPrefix()))),
          //language=java
          java(
            """
              package test;
              import org.springframework.boot.context.properties.ConfigurationProperties;

              @ConfigurationProperties("my.service")
              public class MyProperties {
                  private boolean enabled;
                  private String url;

                  public boolean isEnabled() {
                      return enabled;
                  }

                  public void setEnabled(boolean enabled) {
                      this.enabled = enabled;
                  }

                  public String getUrl() {
                      return url;
                  }

                  public void setUrl(String url) {
                      this.url = url;
                  }
              }
              """,
            """
              package test;
              import org.springframework.boot.context.properties.ConfigurationProperties;

              /*~~(This class reads the properties under `my.service`.)~~>*/@ConfigurationProperties("my.service")
              public class MyProperties {
                  private boolean enabled;
                  private String url;

                  public boolean isEnabled() {
                      return enabled;
                  }

                  public void setEnabled(boolean enabled) {
                      this.enabled = enabled;
                  }

                  public String getUrl() {
                      return url;
                  }

                  public void setUrl(String url) {
                      this.url = url;
                  }
              }
              """
          )
        );
    }

    @Test
    void findConfigurationPropertiesWithExplicitValue() {
        rewriteRun(
          // The parser leaves the reference `PREFIX` to a constant of the annotated class, inside the annotation, without a type.
          spec -> spec.dataTable(ConfigurationPropertiesTable.Row.class, rows ->
              assertThat(rows).singleElement()
                .matches(row -> separatorsToSystem("test/ServerProperties.java").equals(row.getSourcePath()))
                .matches(row -> "test.ServerProperties".equals(row.getClassType()))
                .matches(row -> "app.server".equals(row.getPrefix()))),
          //language=java
          java(
            """
              package test;
              import org.springframework.boot.context.properties.ConfigurationProperties;

              @ConfigurationProperties(value = "app.server")
              public class ServerProperties {
                  private int port;

                  public int getPort() {
                      return port;
                  }

                  public void setPort(int port) {
                      this.port = port;
                  }
              }
              """,
            """
              package test;
              import org.springframework.boot.context.properties.ConfigurationProperties;

              /*~~(This class reads the properties under `app.server`.)~~>*/@ConfigurationProperties(value = "app.server")
              public class ServerProperties {
                  private int port;

                  public int getPort() {
                      return port;
                  }

                  public void setPort(int port) {
                      this.port = port;
                  }
              }
              """
          )
        );
    }

    @Test
    void findConfigurationPropertiesWithPrefix() {
        rewriteRun(
          // The parser leaves the reference `PREFIX` to a constant of the annotated class, inside the annotation, without a type.
          spec -> spec.dataTable(ConfigurationPropertiesTable.Row.class, rows ->
              assertThat(rows).singleElement()
                .matches(row -> separatorsToSystem("test/DatabaseProperties.java").equals(row.getSourcePath()))
                .matches(row -> "test.DatabaseProperties".equals(row.getClassType()))
                .matches(row -> "database.config".equals(row.getPrefix()))),
          //language=java
          java(
            """
              package test;
              import org.springframework.boot.context.properties.ConfigurationProperties;

              @ConfigurationProperties(prefix = "database.config")
              public class DatabaseProperties {
                  private String url;

                  public String getUrl() {
                      return url;
                  }

                  public void setUrl(String url) {
                      this.url = url;
                  }
              }
              """,
            """
              package test;
              import org.springframework.boot.context.properties.ConfigurationProperties;

              /*~~(This class reads the properties under `database.config`.)~~>*/@ConfigurationProperties(prefix = "database.config")
              public class DatabaseProperties {
                  private String url;

                  public String getUrl() {
                      return url;
                  }

                  public void setUrl(String url) {
                      this.url = url;
                  }
              }
              """
          )
        );
    }

    @Test
    void findConfigurationPropertiesWithConstantReference() {
        rewriteRun(
          // The parser leaves the reference `PREFIX` to a constant of the annotated class, inside the annotation, without a type.
          spec -> spec.dataTable(ConfigurationPropertiesTable.Row.class, rows ->
              assertThat(rows).singleElement()
                .matches(row -> separatorsToSystem("test/KubernetesClientProperties.java").equals(row.getSourcePath()))
                .matches(row -> "test.KubernetesClientProperties".equals(row.getClassType()))
                .matches(row -> "spring.cloud.kubernetes.client".equals(row.getPrefix()))).typeValidationOptions(TypeValidation.all().identifiers(false)),
          //language=java
          java(
            """
              package test;
              import org.springframework.boot.context.properties.ConfigurationProperties;

              @ConfigurationProperties(PREFIX)
              public class KubernetesClientProperties {
                  public static final String PREFIX = "spring.cloud.kubernetes.client";

                  private String namespace;

                  public String getNamespace() {
                      return namespace;
                  }

                  public void setNamespace(String namespace) {
                      this.namespace = namespace;
                  }
              }
              """,
            """
              package test;
              import org.springframework.boot.context.properties.ConfigurationProperties;

              /*~~(This class reads the properties under `spring.cloud.kubernetes.client`, the value of `PREFIX`.)~~>*/@ConfigurationProperties(PREFIX)
              public class KubernetesClientProperties {
                  public static final String PREFIX = "spring.cloud.kubernetes.client";

                  private String namespace;

                  public String getNamespace() {
                      return namespace;
                  }

                  public void setNamespace(String namespace) {
                      this.namespace = namespace;
                  }
              }
              """
          )
        );
    }

    @Test
    void findConfigurationPropertiesWithConstantReferenceInValueParam() {
        rewriteRun(
          // The parser leaves the reference `PREFIX` to a constant of the annotated class, inside the annotation, without a type.
          spec -> spec.dataTable(ConfigurationPropertiesTable.Row.class, rows ->
              assertThat(rows).singleElement()
                .matches(row -> separatorsToSystem("test/AppProperties.java").equals(row.getSourcePath()))
                .matches(row -> "test.AppProperties".equals(row.getClassType()))
                .matches(row -> "app.config".equals(row.getPrefix()))).typeValidationOptions(TypeValidation.all().identifiers(false)),
          //language=java
          java(
            """
              package test;
              import org.springframework.boot.context.properties.ConfigurationProperties;

              @ConfigurationProperties(value = PREFIX)
              public class AppProperties {
                  public static final String PREFIX = "app.config";

                  private String name;

                  public String getName() {
                      return name;
                  }

                  public void setName(String name) {
                      this.name = name;
                  }
              }
              """,
            """
              package test;
              import org.springframework.boot.context.properties.ConfigurationProperties;

              /*~~(This class reads the properties under `app.config`, the value of `PREFIX`.)~~>*/@ConfigurationProperties(value = PREFIX)
              public class AppProperties {
                  public static final String PREFIX = "app.config";

                  private String name;

                  public String getName() {
                      return name;
                  }

                  public void setName(String name) {
                      this.name = name;
                  }
              }
              """
          )
        );
    }

    @Test
    void findConfigurationPropertiesWithConstantOfAnotherClass() {
        rewriteRun(
          spec -> spec.dataTable(ConfigurationPropertiesTable.Row.class, rows ->
              assertThat(rows).extracting(ConfigurationPropertiesTable.Row::getClassType, ConfigurationPropertiesTable.Row::getPrefix)
                .containsExactlyInAnyOrder(
                  tuple("test.QualifiedProperties", "app.qualified"),
                  tuple("test.ImportedProperties", "app.imported"),
                  tuple("test.OwnProperties", "app.own"))),
          //language=java
          java(
            """
              package test;
              import org.springframework.boot.context.properties.ConfigurationProperties;

              @ConfigurationProperties(prefix = Prefixes.QUALIFIED)
              public class QualifiedProperties {
              }
              """,
            """
              package test;
              import org.springframework.boot.context.properties.ConfigurationProperties;

              /*~~(This class reads the properties under `app.qualified`, the value of `QUALIFIED`.)~~>*/@ConfigurationProperties(prefix = Prefixes.QUALIFIED)
              public class QualifiedProperties {
              }
              """
          ),
          //language=java
          java(
            """
              package test;
              import org.springframework.boot.context.properties.ConfigurationProperties;

              import static test.MorePrefixes.IMPORTED;

              @ConfigurationProperties(IMPORTED)
              public class ImportedProperties {
              }
              """,
            """
              package test;
              import org.springframework.boot.context.properties.ConfigurationProperties;

              import static test.MorePrefixes.IMPORTED;

              /*~~(This class reads the properties under `app.imported`, the value of `IMPORTED`.)~~>*/@ConfigurationProperties(IMPORTED)
              public class ImportedProperties {
              }
              """
          ),
          //language=java
          java(
            """
              package test;
              import org.springframework.boot.context.properties.ConfigurationProperties;

              @ConfigurationProperties(OwnProperties.PREFIX)
              public class OwnProperties {
                  static final String PREFIX = "app.own";
              }
              """,
            """
              package test;
              import org.springframework.boot.context.properties.ConfigurationProperties;

              /*~~(This class reads the properties under `app.own`, the value of `PREFIX`.)~~>*/@ConfigurationProperties(OwnProperties.PREFIX)
              public class OwnProperties {
                  static final String PREFIX = "app.own";
              }
              """
          ),
          //language=java
          java(
            """
              package test;

              public class Prefixes {
                  public static final String QUALIFIED = "app.qualified";
              }
              """
          ),
          //language=java
          java(
            """
              package test;

              public interface MorePrefixes {
                  String IMPORTED = "app.imported";
              }
              """
          )
        );
    }

    @Test
    void nameTheConstantOfACompiledClass() {
        rewriteRun(
          spec -> spec.dataTable(ConfigurationPropertiesTable.Row.class, rows ->
              assertThat(rows).singleElement().matches(row -> row.getPrefix().isEmpty()))
            .parser(JavaParser.fromJavaVersion()
              .classpathFromResources(new InMemoryExecutionContext(), "spring-boot-2.7")
              .dependsOn(
                """
                  package lib;

                  public class Prefixes {
                      public static final String LIBRARY = "app.library";
                  }
                  """)),
          //language=java
          java(
            """
              package test;
              import lib.Prefixes;
              import org.springframework.boot.context.properties.ConfigurationProperties;

              @ConfigurationProperties(Prefixes.LIBRARY)
              public class LibraryProperties {
              }
              """,
            """
              package test;
              import lib.Prefixes;
              import org.springframework.boot.context.properties.ConfigurationProperties;

              /*~~(This class reads the properties under the prefix in `LIBRARY`.)~~>*/@ConfigurationProperties(Prefixes.LIBRARY)
              public class LibraryProperties {
              }
              """
          )
        );
    }

    @Test
    void ignoreNonConfigurationPropertiesClasses() {
        rewriteRun(
          //language=java
          java(
            """
              package test;

              public class RegularClass {
                  private String property;

                  public String getProperty() {
                      return property;
                  }

                  public void setProperty(String property) {
                      this.property = property;
                  }
              }
              """
          )
        );
    }
}
