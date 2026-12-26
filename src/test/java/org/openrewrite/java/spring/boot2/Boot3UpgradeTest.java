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
import org.openrewrite.DocumentExample;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.Issue;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.openrewrite.java.Assertions.*;
import static org.openrewrite.maven.Assertions.pomXml;

class Boot3UpgradeTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec
                .recipeFromResources("org.openrewrite.java.spring.boot3.UpgradeSpringBoot_3_0")
                .parser(JavaParser.fromJavaVersion()
                        .classpathFromResources(new InMemoryExecutionContext(),
                                "spring-context-5",
                                "spring-data-jpa-2.7",
                                "spring-web-5.3",
                                "spring-boot-2.7",
                                "spring-core-5",
                                "javax.persistence-api-2",
                                "validation-api-2",
                                "jakarta.xml.bind-api-2"));
    }

    @DocumentExample
    @Issue("https://github.com/openrewrite/rewrite-spring/issues/486")
    @Test
    void xmlBindMissing() {
        rewriteRun(
                mavenProject("project",
                        //language=xml
                        pomXml(
                                """
                                        <project>
                                          <modelVersion>4.0.0</modelVersion>
                                          <groupId>org.springframework.samples</groupId>
                                          <artifactId>spring-petclinic</artifactId>
                                          <version>2.7.3</version>

                                          <parent>
                                            <groupId>org.springframework.boot</groupId>
                                            <artifactId>spring-boot-starter-parent</artifactId>
                                            <version>2.7.3</version>
                                          </parent>
                                          <name>petclinic</name>

                                          <properties>
                                            <java.version>1.8</java.version>
                                          </properties>

                                          <dependencies>
                                            <dependency>
                                              <groupId>org.springframework.boot</groupId>
                                              <artifactId>spring-boot-starter-data-jpa</artifactId>
                                            </dependency>
                                            <dependency>
                                              <groupId>org.springframework.boot</groupId>
                                              <artifactId>spring-boot-starter-validation</artifactId>
                                            </dependency>
                                            <dependency>
                                              <groupId>org.ehcache</groupId>
                                              <artifactId>ehcache</artifactId>
                                            </dependency>
                                          </dependencies>
                                        </project>
                                        """,
                                """
                                        <project>
                                          <modelVersion>4.0.0</modelVersion>
                                          <groupId>org.springframework.samples</groupId>
                                          <artifactId>spring-petclinic</artifactId>
                                          <version>2.7.3</version>

                                          <parent>
                                            <groupId>org.springframework.boot</groupId>
                                            <artifactId>spring-boot-starter-parent</artifactId>
                                            <version>3.0.13</version>
                                          </parent>
                                          <name>petclinic</name>

                                          <properties>
                                            <java.version>17</java.version>
                                          </properties>

                                          <dependencies>
                                            <dependency>
                                              <groupId>jakarta.xml.bind</groupId>
                                              <artifactId>jakarta.xml.bind-api</artifactId>
                                            </dependency>
                                            <dependency>
                                              <groupId>org.springframework.boot</groupId>
                                              <artifactId>spring-boot-starter-data-jpa</artifactId>
                                            </dependency>
                                            <dependency>
                                              <groupId>org.springframework.boot</groupId>
                                              <artifactId>spring-boot-starter-validation</artifactId>
                                            </dependency>
                                            <dependency>
                                              <groupId>org.ehcache</groupId>
                                              <artifactId>ehcache</artifactId>
                                              <classifier>jakarta</classifier>
                                            </dependency>
                                          </dependencies>
                                        </project>
                                        """
                        ),
                        //language=java
                        srcMainJava(
                                java(
                                        """
                                                package org.springframework.samples.petclinic.vet;

                                                import java.io.Serializable;

                                                import javax.persistence.Column;
                                                import javax.persistence.Entity;
                                                import javax.persistence.GeneratedValue;
                                                import javax.persistence.GenerationType;
                                                import javax.persistence.Id;
                                                import javax.persistence.Table;

                                                @Entity
                                                @Table(name = "specialties")
                                                public class Specialty implements Serializable {

                                                    @Id
                                                    @GeneratedValue(strategy = GenerationType.IDENTITY)
                                                    private Integer id;

                                                    @Column(name = "name")
                                                    private String name;

                                                    public Integer getId() {
                                                        return id;
                                                    }

                                                    public void setId(Integer id) {
                                                        this.id = id;
                                                    }

                                                    public boolean isNew() {
                                                        return this.id == null;
                                                    }


                                                    public String getName() {
                                                        return this.name;
                                                    }

                                                    public void setName(String name) {
                                                        this.name = name;
                                                    }


                                                }
                                                """,
                                        """
                                                package org.springframework.samples.petclinic.vet;

                                                import java.io.Serializable;

                                                import jakarta.persistence.Column;
                                                import jakarta.persistence.Entity;
                                                import jakarta.persistence.GeneratedValue;
                                                import jakarta.persistence.GenerationType;
                                                import jakarta.persistence.Id;
                                                import jakarta.persistence.Table;

                                                @Entity
                                                @Table(name = "specialties")
                                                public class Specialty implements Serializable {

                                                    @Id
                                                    @GeneratedValue(strategy = GenerationType.IDENTITY)
                                                    private Integer id;

                                                    @Column(name = "name")
                                                    private String name;

                                                    public Integer getId() {
                                                        return id;
                                                    }

                                                    public void setId(Integer id) {
                                                        this.id = id;
                                                    }

                                                    public boolean isNew() {
                                                        return this.id == null;
                                                    }


                                                    public String getName() {
                                                        return this.name;
                                                    }

                                                    public void setName(String name) {
                                                        this.name = name;
                                                    }


                                                }
                                                """
                                ),
                                java(
                                        """
                                                package org.springframework.samples.petclinic.vet;

                                                import java.io.Serializable;
                                                import java.util.ArrayList;
                                                import java.util.Collections;
                                                import java.util.HashSet;
                                                import java.util.List;
                                                import java.util.Set;

                                                import javax.persistence.Column;
                                                import javax.persistence.Entity;
                                                import javax.persistence.FetchType;
                                                import javax.persistence.GeneratedValue;
                                                import javax.persistence.GenerationType;
                                                import javax.persistence.Id;
                                                import javax.persistence.JoinColumn;
                                                import javax.persistence.JoinTable;
                                                import javax.persistence.ManyToMany;
                                                import javax.persistence.Table;
                                                import javax.validation.constraints.NotEmpty;
                                                import javax.xml.bind.annotation.XmlElement;

                                                @Entity
                                                @Table(name = "vets")
                                                public class Vet implements Serializable {

                                                    @Id
                                                    @GeneratedValue(strategy = GenerationType.IDENTITY)
                                                    private Integer id;

                                                    @Column(name = "name")
                                                    private String name;

                                                    @Column(name = "first_name")
                                                    @NotEmpty
                                                    private String firstName;

                                                    @Column(name = "last_name")
                                                    @NotEmpty
                                                    private String lastName;

                                                    @ManyToMany(fetch = FetchType.EAGER)
                                                    @JoinTable(name = "vet_specialties", joinColumns = @JoinColumn(name = "vet_id"),
                                                            inverseJoinColumns = @JoinColumn(name = "specialty_id"))
                                                    private Set<Specialty> specialties;

                                                    public Integer getId() {
                                                        return id;
                                                    }

                                                    public void setId(Integer id) {
                                                        this.id = id;
                                                    }

                                                    public boolean isNew() {
                                                        return this.id == null;
                                                    }

                                                    public String getName() {
                                                        return this.name;
                                                    }

                                                    public void setName(String name) {
                                                        this.name = name;
                                                    }

                                                    protected Set<Specialty> getSpecialtiesInternal() {
                                                        if (this.specialties == null) {
                                                            this.specialties = new HashSet<>();
                                                        }
                                                        return this.specialties;
                                                    }

                                                    protected void setSpecialtiesInternal(Set<Specialty> specialties) {
                                                        this.specialties = specialties;
                                                    }

                                                    @XmlElement
                                                    public List<Specialty> getSpecialties() {
                                                        List<Specialty> sortedSpecs = new ArrayList<>(getSpecialtiesInternal());
                                                        return Collections.unmodifiableList(sortedSpecs);
                                                    }

                                                    public int getNrOfSpecialties() {
                                                        return getSpecialtiesInternal().size();
                                                    }

                                                    public void addSpecialty(Specialty specialty) {
                                                        getSpecialtiesInternal().add(specialty);
                                                    }

                                                    public String getFirstName() {
                                                        return this.firstName;
                                                    }

                                                    public void setFirstName(String firstName) {
                                                        this.firstName = firstName;
                                                    }

                                                    public String getLastName() {
                                                        return this.lastName;
                                                    }

                                                    public void setLastName(String lastName) {
                                                        this.lastName = lastName;
                                                    }
                                                }
                                                """,
                                        """
                                                package org.springframework.samples.petclinic.vet;

                                                import java.io.Serializable;
                                                import java.util.ArrayList;
                                                import java.util.Collections;
                                                import java.util.HashSet;
                                                import java.util.List;
                                                import java.util.Set;

                                                import jakarta.persistence.Column;
                                                import jakarta.persistence.Entity;
                                                import jakarta.persistence.FetchType;
                                                import jakarta.persistence.GeneratedValue;
                                                import jakarta.persistence.GenerationType;
                                                import jakarta.persistence.Id;
                                                import jakarta.persistence.JoinColumn;
                                                import jakarta.persistence.JoinTable;
                                                import jakarta.persistence.ManyToMany;
                                                import jakarta.persistence.Table;
                                                import jakarta.validation.constraints.NotEmpty;
                                                import jakarta.xml.bind.annotation.XmlElement;

                                                @Entity
                                                @Table(name = "vets")
                                                public class Vet implements Serializable {

                                                    @Id
                                                    @GeneratedValue(strategy = GenerationType.IDENTITY)
                                                    private Integer id;

                                                    @Column(name = "name")
                                                    private String name;

                                                    @Column(name = "first_name")
                                                    @NotEmpty
                                                    private String firstName;

                                                    @Column(name = "last_name")
                                                    @NotEmpty
                                                    private String lastName;

                                                    @ManyToMany(fetch = FetchType.EAGER)
                                                    @JoinTable(name = "vet_specialties", joinColumns = @JoinColumn(name = "vet_id"),
                                                            inverseJoinColumns = @JoinColumn(name = "specialty_id"))
                                                    private Set<Specialty> specialties;

                                                    public Integer getId() {
                                                        return id;
                                                    }

                                                    public void setId(Integer id) {
                                                        this.id = id;
                                                    }

                                                    public boolean isNew() {
                                                        return this.id == null;
                                                    }

                                                    public String getName() {
                                                        return this.name;
                                                    }

                                                    public void setName(String name) {
                                                        this.name = name;
                                                    }

                                                    protected Set<Specialty> getSpecialtiesInternal() {
                                                        if (this.specialties == null) {
                                                            this.specialties = new HashSet<>();
                                                        }
                                                        return this.specialties;
                                                    }

                                                    protected void setSpecialtiesInternal(Set<Specialty> specialties) {
                                                        this.specialties = specialties;
                                                    }

                                                    @XmlElement
                                                    public List<Specialty> getSpecialties() {
                                                        List<Specialty> sortedSpecs = new ArrayList<>(getSpecialtiesInternal());
                                                        return Collections.unmodifiableList(sortedSpecs);
                                                    }

                                                    public int getNrOfSpecialties() {
                                                        return getSpecialtiesInternal().size();
                                                    }

                                                    public void addSpecialty(Specialty specialty) {
                                                        getSpecialtiesInternal().add(specialty);
                                                    }

                                                    public String getFirstName() {
                                                        return this.firstName;
                                                    }

                                                    public void setFirstName(String firstName) {
                                                        this.firstName = firstName;
                                                    }

                                                    public String getLastName() {
                                                        return this.lastName;
                                                    }

                                                    public void setLastName(String lastName) {
                                                        this.lastName = lastName;
                                                    }
                                                }
                                                """
                                )
                        )
                )
        );
    }

    @Test
    void hibernateEndsOnOrm61() {
        rewriteRun(
                //language=xml
                pomXml(
                        """
                                <project>
                                  <modelVersion>4.0.0</modelVersion>
                                  <groupId>com.example</groupId>
                                  <artifactId>app</artifactId>
                                  <version>1.0.0</version>
                                  <dependencies>
                                    <dependency>
                                      <groupId>org.hibernate</groupId>
                                      <artifactId>hibernate-core</artifactId>
                                      <version>5.4.33.Final</version>
                                    </dependency>
                                  </dependencies>
                                </project>
                                """,
                        spec -> spec.after(actual -> assertThat(actual)
                                .containsPattern("<groupId>org.hibernate.orm</groupId>\\s*<artifactId>hibernate-core</artifactId>\\s*<version>6\\.1\\.\\d+\\.Final</version>")
                                .doesNotContain("hibernate-core-jakarta")
                                .actual())
                )
        );
    }
}
