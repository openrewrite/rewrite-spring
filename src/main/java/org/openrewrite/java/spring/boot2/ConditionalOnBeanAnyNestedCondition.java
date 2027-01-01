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

import lombok.Getter;
import org.openrewrite.*;
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.AnnotationMatcher;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.tree.Expression;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.Statement;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static java.util.stream.Collectors.joining;

public class ConditionalOnBeanAnyNestedCondition extends Recipe {

    @Getter
    final String displayName = "Migrate multi-condition `@ConditionalOnBean` annotations";

    @Getter
    final String description = "Migrate multi-condition `@ConditionalOnBean` annotations to `AnyNestedCondition`.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(new UsesType<>("org.springframework.boot.autoconfigure.condition.ConditionalOnBean", false), new ConditionalOnBeanAnyNestedConditionVisitor());
    }

    private static class ConditionalOnBeanAnyNestedConditionVisitor extends JavaIsoVisitor<ExecutionContext> {
        private static final String ANY_CONDITION_TEMPLATES = "any_condition_templates";
        private static final AnnotationMatcher CONDITIONAL_BEAN = new AnnotationMatcher("@org.springframework.boot.autoconfigure.condition.ConditionalOnBean");


        @Override
        public J.Annotation visitAnnotation(J.Annotation annotation, ExecutionContext ctx) {
            J.Annotation a = super.visitAnnotation(annotation, ctx);

            if (CONDITIONAL_BEAN.matches(a) && a.getArguments() != null && a.getArguments().size() == 1) {
                // First check for an array of Class arguments
                List<String> conditionalOnBeanCandidates = new ArrayList<>();
                for (Expression p : a.getArguments()) {
                    if (p instanceof J.NewArray) {
                        J.NewArray na = (J.NewArray) p;
                        if (na.getInitializer() != null && na.getInitializer().size() > 1) {
                            for (Expression expression : na.getInitializer()) {
                                if (!(expression instanceof J.FieldAccess) ||
                                        !(((J.FieldAccess) expression).getTarget() instanceof J.Identifier)) {
                                    return a;
                                }
                                conditionalOnBeanCandidates.add(((J.Identifier) ((J.FieldAccess) expression).getTarget()).getSimpleName());
                            }
                        }
                    }
                }

                String nestedConditionParameterFormat = "%s.class";

                // If class arguments are not found then search for an array of type arguments
                if (conditionalOnBeanCandidates.isEmpty()) {
                    for (Expression arg : a.getArguments()) {
                        if (arg instanceof J.Assignment &&
                                ((J.Assignment) arg).getAssignment() instanceof J.NewArray &&
                                "type".equals(((J.Identifier) ((J.Assignment) arg).getVariable()).getSimpleName())) {
                            J.NewArray na = (J.NewArray) ((J.Assignment) arg).getAssignment();
                            if (na.getInitializer() != null) {
                                for (Expression l : na.getInitializer()) {
                                    if (!(l instanceof J.Literal) || ((J.Literal) l).getValue() == null) {
                                        return a;
                                    }
                                    conditionalOnBeanCandidates.add(((J.Literal) l).getValue().toString());
                                }
                            }
                        }
                    }

                    nestedConditionParameterFormat = "type = \"%s\"";
                }

                if (!conditionalOnBeanCandidates.isEmpty()) {
                    String conditionalClassName = conditionalClassNameFromCandidates(conditionalOnBeanCandidates);
                    J.ClassDeclaration enclosingClass = getCursor().firstEnclosingOrThrow(J.ClassDeclaration.class);
                    // An annotation on the class itself is outside its body, where the nested class is only visible
                    // with a qualified name, and only when it is not private
                    boolean onClass = getCursor().getParentTreeCursor().getValue() == enclosingClass;

                    // Replacing the annotation will be performed by the JavaTemplate.
                    // The associated conditional class must exist for the JavaTemplate to generate a type attributed AST
                    J.ClassDeclaration anyConditionClass = null;
                    for (Statement statement : enclosingClass.getBody().getStatements()) {
                        if (statement instanceof J.ClassDeclaration) {
                            J.ClassDeclaration c = (J.ClassDeclaration) statement;
                            if (c.getSimpleName().equals(conditionalClassName)) {
                                anyConditionClass = c;
                                break;
                            }
                        }
                    }

                    if (anyConditionClass != null) {
                        a = JavaTemplate.builder("@Conditional(#{}.class)")
                                .imports("org.springframework.context.annotation.Conditional")
                                .javaParser(JavaParser.fromJavaVersion()
                                        .classpathFromResources(ctx, "spring-context-5.*", "spring-boot-autoconfigure-2.*"))
                                .build()
                                .apply(
                                        getCursor(),
                                        a.getCoordinates().replace(),
                                        onClass ? enclosingClass.getSimpleName() + "." + conditionalClassName : conditionalClassName
                                );
                        JavaType conditionType = anyConditionClass.getType();
                        a = a.withArguments(ListUtils.map(a.getArguments(), arg -> {
                            J.FieldAccess classLiteral = (J.FieldAccess) arg;
                            return classLiteral.withTarget(classLiteral.getTarget().withType(conditionType));
                        }));
                        maybeAddImport("org.springframework.context.annotation.Conditional");
                    } else {
                        // add the new conditional class template string to the parent ClassDeclaration Cursor
                        Cursor classDeclarationCursor = getCursor().dropParentUntil(it -> it instanceof J.ClassDeclaration || it == Cursor.ROOT_VALUE);
                        Map<String, String> anyConditionClasses = classDeclarationCursor.computeMessageIfAbsent(ANY_CONDITION_TEMPLATES, k -> new TreeMap<>());
                        String template = anyConditionClassTemplate(conditionalOnBeanCandidates, nestedConditionParameterFormat);
                        if (onClass) {
                            anyConditionClasses.put(conditionalClassName, template);
                        } else {
                            anyConditionClasses.putIfAbsent(conditionalClassName, "private " + template);
                        }
                    }
                }
            }
            return a;
        }

        @Override
        public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
            J.ClassDeclaration c = super.visitClassDeclaration(classDecl, ctx);
            Map<String, String> conditionalTemplates = getCursor().pollMessage(ANY_CONDITION_TEMPLATES);
            if (conditionalTemplates != null && !conditionalTemplates.isEmpty()) {
                for (String s : conditionalTemplates.values()) {
                    JavaTemplate t = JavaTemplate.builder(s)
                            .contextSensitive()
                            .imports("org.springframework.boot.autoconfigure.condition.AnyNestedCondition",
                                    "org.springframework.boot.autoconfigure.condition.ConditionalOnBean")
                            .javaParser(JavaParser.fromJavaVersion()
                                    .classpathFromResources(ctx, "spring-context-5.*", "spring-boot-autoconfigure-2.*"))
                            .build();

                    c = t.apply(getCursor(), c.getBody().getCoordinates().lastStatement());
                    updateCursor(c);
                }

                // Schedule another visit to modify the associated annotations now that the new conditional classes have been added to the AST
                doAfterVisit(new ConditionalOnBeanAnyNestedConditionVisitor());
                maybeAddImport("org.springframework.boot.autoconfigure.condition.AnyNestedCondition");
                maybeAddImport("org.springframework.boot.autoconfigure.condition.ConditionalOnBean");
            }
            return c;
        }

        private String conditionalClassNameFromCandidates(List<String> conditionalCandidates) {
            return "Condition" + conditionalCandidates.stream().sorted().map(this::getSimpleName).collect(joining("Or"));
        }

        private String anyConditionClassTemplate(List<String> conditionalIdentifiers, String parameterFormatString) {
            String conditionalClassFormat = "@ConditionalOnBean(" + parameterFormatString + ")class %sCondition {}";
            String conditionClassName = conditionalClassNameFromCandidates(conditionalIdentifiers);
            StringBuilder s = new StringBuilder("static class ").append(conditionClassName)
                    .append(" extends AnyNestedCondition {")
                    .append(conditionClassName).append("(){super(ConfigurationPhase.REGISTER_BEAN);}");
            conditionalIdentifiers.stream().sorted().forEach(ci -> s.append(String.format(conditionalClassFormat, ci, getSimpleName(ci))));
            s.append("}");
            return s.toString();
        }

        private String getSimpleName(String type) {
            String t = type;
            if (t.endsWith(".class")) {
                t = t.substring(0, t.lastIndexOf("."));
            }
            if (t.contains(".")) {
                t = t.substring(t.lastIndexOf(".") + 1);
            }
            return t;
        }
    }
}
