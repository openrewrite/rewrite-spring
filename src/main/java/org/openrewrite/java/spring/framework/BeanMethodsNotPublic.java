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

import lombok.Getter;
import org.jspecify.annotations.Nullable;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.ScanningRecipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.AnnotationMatcher;
import org.openrewrite.java.ChangeMethodAccessLevelVisitor;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.service.AnnotationService;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaSourceFile;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.TypeUtils;

import java.util.HashSet;
import java.util.Set;

public class BeanMethodsNotPublic extends ScanningRecipe<Set<String>> {
    private static final String BEAN = "org.springframework.context.annotation.Bean";
    private static final AnnotationMatcher BEAN_ANNOTATION_MATCHER = new AnnotationMatcher("@" + BEAN);

    @Getter
    final String displayName = "Remove `public` from `@Bean` methods";

    @Getter
    final String description = "Remove public modifier from `@Bean` methods. They no longer have to be public visibility to be usable by Spring.";

    // The `@Bean` methods that code in another package calls, references or overrides
    @Override
    public Set<String> getInitialValue(ExecutionContext ctx) {
        return new HashSet<>();
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getScanner(Set<String> usedElsewhere) {
        return new JavaIsoVisitor<ExecutionContext>() {
            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                addUse(method.getMethodType());
                return super.visitMethodInvocation(method, ctx);
            }

            @Override
            public J.MemberReference visitMemberReference(J.MemberReference memberRef, ExecutionContext ctx) {
                addUse(memberRef.getMethodType());
                return super.visitMemberReference(memberRef, ctx);
            }

            @Override
            public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration method, ExecutionContext ctx) {
                addUse(TypeUtils.findOverriddenMethod(method.getMethodType()).orElse(null));
                return super.visitMethodDeclaration(method, ctx);
            }

            private void addUse(JavaType.@Nullable Method method) {
                if (method != null && method.getAnnotations().stream().anyMatch(a -> TypeUtils.isOfClassType(a, BEAN)) &&
                        !method.getDeclaringType().getPackageName().equals(packageName())) {
                    usedElsewhere.add(key(method));
                }
            }

            private String packageName() {
                J.Package pkg = getCursor().firstEnclosingOrThrow(JavaSourceFile.class).getPackageDeclaration();
                return pkg == null ? "" : pkg.getPackageName();
            }
        };
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor(Set<String> usedElsewhere) {
        return Preconditions.check(new UsesType<>(BEAN, false), new JavaIsoVisitor<ExecutionContext>() {
            @Override
            public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration method, ExecutionContext ctx) {
                if (service(AnnotationService.class).matches(getCursor(), BEAN_ANNOTATION_MATCHER) &&
                        method.hasModifier(J.Modifier.Type.Public) && method.getMethodType() != null && !TypeUtils.isOverride(method.getMethodType())) {
                    // remove public modifier and copy any associated comments to the method
                    if (!usedElsewhere.contains(key(method.getMethodType()))) {
                        doAfterVisit(new ChangeMethodAccessLevelVisitor<>(new MethodMatcher(method), null));
                    }
                }
                return super.visitMethodDeclaration(method, ctx);
            }
        });
    }

    // Without the parameter types, as those of a call have the caller's type arguments in place of the type variables
    private static String key(JavaType.Method method) {
        return method.getDeclaringType().getFullyQualifiedName() + "#" + method.getName() + "/" + method.getParameterTypes().size();
    }
}
