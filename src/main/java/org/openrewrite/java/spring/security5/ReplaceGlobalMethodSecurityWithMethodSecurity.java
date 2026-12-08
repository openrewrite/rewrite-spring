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
package org.openrewrite.java.spring.security5;

import lombok.Getter;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.AnnotationMatcher;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.RemoveMethodInvocationsVisitor;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.tree.Expression;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.TypeUtils;

import java.util.List;

public class ReplaceGlobalMethodSecurityWithMethodSecurity extends Recipe {
    private static final AnnotationMatcher ENABLE_GLOBAL_METHOD_SECURITY_MATCHER =
            new AnnotationMatcher("@org.springframework.security.config.annotation.method.configuration.EnableGlobalMethodSecurity");

    private static final String ENABLE_GLOBAL_METHOD_SECURITY_FQN = "org.springframework.security.config.annotation.method.configuration.EnableGlobalMethodSecurity";
    private static final String ENABLE_METHOD_SECURITY_FQN = "org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity";
    private static final String GLOBAL_METHOD_SECURITY_CONFIGURATION_FQN = "org.springframework.security.config.annotation.method.configuration.GlobalMethodSecurityConfiguration";

    @Getter
    final String displayName = "Replace global method security with method security";

    @Getter
    final String description = "`@EnableGlobalMethodSecurity` and `<global-method-security>` are deprecated in favor of " +
            "`@EnableMethodSecurity` and `<method-security>`, respectively. The new annotation and XML " +
            "element activate Spring’s pre-post annotations by default and use AuthorizationManager internally. " +
            "Classes that extend `GlobalMethodSecurityConfiguration` keep `@EnableGlobalMethodSecurity`, which that class requires.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(
                new UsesType<>("org.springframework.security.config.annotation.method.configuration.EnableGlobalMethodSecurity", false),
                new JavaIsoVisitor<ExecutionContext>() {
                    @Override
                    public J.Annotation visitAnnotation(J.Annotation annotation, ExecutionContext ctx) {
                        annotation = super.visitAnnotation(annotation, ctx);
                        if (!ENABLE_GLOBAL_METHOD_SECURITY_MATCHER.matches(annotation)) {
                            return annotation;
                        }
                        if (mayExtendGlobalMethodSecurityConfiguration(getCursor().firstEnclosingOrThrow(J.ClassDeclaration.class))) {
                            return annotation;
                        }

                        maybeRemoveImport(ENABLE_GLOBAL_METHOD_SECURITY_FQN);
                        maybeAddImport(ENABLE_METHOD_SECURITY_FQN);
                        J.Annotation replacementAnnotation = JavaTemplate.builder("@EnableMethodSecurity(prePostEnabled = false)")
                                .javaParser(JavaParser.fromJavaVersion()
                                        .classpathFromResources(ctx, "spring-security-config-5.8.+"))
                                .imports(ENABLE_METHOD_SECURITY_FQN)
                                .build()
                                .apply(getCursor(), annotation.getCoordinates().replace());

                        List<Expression> oldArgs = annotation.getArguments();
                        if (oldArgs == null || oldArgs.isEmpty() || oldArgs.get(0) instanceof J.Empty) {
                            return replacementAnnotation;
                        }

                        List<Expression> newArgs;
                        if (oldArgs.stream().noneMatch(this::isPrePostEnabled)) {
                            newArgs = ListUtils.concat(oldArgs, replacementAnnotation.getArguments().get(0));
                        } else {
                            newArgs = ListUtils.filter(oldArgs, arg -> !isPrePostEnabledTrue(arg));
                        }
                        return autoFormat(replacementAnnotation.withArguments(newArgs), ctx);
                    }

                    private boolean mayExtendGlobalMethodSecurityConfiguration(J.ClassDeclaration classDecl) {
                        return classDecl.getExtends() != null && classDecl.getExtends().getType() instanceof JavaType.Unknown ||
                               TypeUtils.isAssignableTo(GLOBAL_METHOD_SECURITY_CONFIGURATION_FQN, classDecl.getType());
                    }

                    private boolean isPrePostEnabled(Expression arg) {
                        if (arg instanceof J.Assignment) {
                            Expression variable = ((J.Assignment) arg).getVariable();
                            return variable instanceof J.Identifier && "prePostEnabled".equals(((J.Identifier) variable).getSimpleName());
                        }
                        return false;
                    }

                    private boolean isPrePostEnabledTrue(Expression arg) {
                        return isPrePostEnabled(arg) && RemoveMethodInvocationsVisitor.isTrue(((J.Assignment) arg).getAssignment());
                    }
                }
        );
    }

}
