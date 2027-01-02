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
import org.openrewrite.java.tree.Flag;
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

    // The `@Bean` methods that code in another package calls, references, imports or overrides, and those used
    // through a class of another package. Also those with which a subclass implements an interface.
    @Override
    public Set<String> getInitialValue(ExecutionContext ctx) {
        return new HashSet<>();
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getScanner(Set<String> usedElsewhere) {
        return new JavaIsoVisitor<ExecutionContext>() {
            @Override
            public J.Import visitImport(J.Import anImport, ExecutionContext ctx) {
                if (anImport.isStatic()) {
                    JavaType.FullyQualified type = TypeUtils.asFullyQualified(anImport.getQualid().getTarget().getType());
                    for (JavaType.FullyQualified t = type; t != null; t = t.getSupertype()) {
                        for (JavaType.Method method : t.getMethods()) {
                            if (method.getName().equals(anImport.getQualid().getSimpleName())) {
                                addUse(method, type);
                            }
                        }
                    }
                }
                return super.visitImport(anImport, ctx);
            }

            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                if (method.getSelect() != null) {
                    addUse(method.getMethodType(), method.getSelect().getType());
                } else {
                    addUse(method.getMethodType(), null);
                    getCursor().getPathAsStream(J.ClassDeclaration.class::isInstance)
                            .forEach(c -> addUse(method.getMethodType(), ((J.ClassDeclaration) c).getType()));
                }
                return super.visitMethodInvocation(method, ctx);
            }

            @Override
            public J.MemberReference visitMemberReference(J.MemberReference memberRef, ExecutionContext ctx) {
                addUse(memberRef.getMethodType(), memberRef.getContaining().getType());
                return super.visitMemberReference(memberRef, ctx);
            }

            @Override
            public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration method, ExecutionContext ctx) {
                addUse(TypeUtils.findOverriddenMethod(method.getMethodType()).orElse(null), null);
                return super.visitMethodDeclaration(method, ctx);
            }

            @Override
            public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                JavaType.FullyQualified type = classDecl.getType();
                for (JavaType.FullyQualified s = type == null ? null : type.getSupertype(); s != null; s = s.getSupertype()) {
                    for (JavaType.Method inherited : s.getMethods()) {
                        if (isBean(inherited) && implementsInterfaceOf(type, inherited)) {
                            usedElsewhere.add(key(inherited));
                        }
                    }
                }
                return super.visitClassDeclaration(classDecl, ctx);
            }

            private boolean implementsInterfaceOf(JavaType.@Nullable FullyQualified type, JavaType.Method inherited) {
                for (JavaType.FullyQualified t = type; t != null; t = t.getSupertype()) {
                    for (JavaType.FullyQualified i : t.getInterfaces()) {
                        if (i.getMethods().stream().anyMatch(m -> isSameSignature(m, inherited)) || implementsInterfaceOf(i, inherited)) {
                            return true;
                        }
                    }
                }
                return false;
            }

            private boolean isBean(JavaType.Method method) {
                return method.getAnnotations().stream().anyMatch(a -> TypeUtils.isOfClassType(a, BEAN));
            }

            private void addUse(JavaType.@Nullable Method method, @Nullable JavaType through) {
                if (method != null && isBean(method) &&
                        (!method.getDeclaringType().getPackageName().equals(packageName()) ||
                                isInheritedByAnotherPackage(method.getDeclaringType(), through))) {
                    usedElsewhere.add(key(method));
                }
            }

            // A class doesn't inherit the package-private methods of another package, so nobody can use them through it
            private boolean isInheritedByAnotherPackage(JavaType.FullyQualified declaring, @Nullable JavaType through) {
                if (through instanceof JavaType.GenericTypeVariable) {
                    return ((JavaType.GenericTypeVariable) through).getBounds().stream().anyMatch(b -> isInheritedByAnotherPackage(declaring, b));
                }
                if (through instanceof JavaType.Intersection) {
                    return ((JavaType.Intersection) through).getBounds().stream().anyMatch(b -> isInheritedByAnotherPackage(declaring, b));
                }
                if (TypeUtils.isAssignableTo(declaring.getFullyQualifiedName(), through)) {
                    for (JavaType.FullyQualified t = TypeUtils.asFullyQualified(through); t != null; t = t.getSupertype()) {
                        if (TypeUtils.isOfClassType(t, declaring.getFullyQualifiedName())) {
                            return false;
                        }
                        if (!t.getPackageName().equals(declaring.getPackageName())) {
                            return true;
                        }
                    }
                }
                return false;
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
                    if (!usedElsewhere.contains(key(method.getMethodType())) &&
                            !hidesStaticMethod(method.getMethodType()) && !isRecordAccessor(method)) {
                        doAfterVisit(new ChangeMethodAccessLevelVisitor<>(new MethodMatcher(method), null));
                    }
                }
                return super.visitMethodDeclaration(method, ctx);
            }

            private boolean hidesStaticMethod(JavaType.Method method) {
                if (method.hasFlags(Flag.Static)) {
                    for (JavaType.FullyQualified s = method.getDeclaringType().getSupertype(); s != null; s = s.getSupertype()) {
                        if (s.getMethods().stream().anyMatch(m -> m.hasFlags(Flag.Static) && isSameSignature(m, method))) {
                            return true;
                        }
                    }
                }
                return false;
            }

            private boolean isRecordAccessor(J.MethodDeclaration method) {
                JavaType.Method type = method.getMethodType();
                return type != null && type.getParameterTypes().isEmpty() &&
                        type.getDeclaringType().getKind() == JavaType.FullyQualified.Kind.Record &&
                        type.getDeclaringType().getMembers().stream().anyMatch(f -> !f.hasFlags(Flag.Static) && f.getName().equals(type.getName()));
            }
        });
    }

    // Compares no parameter types, as those of a generic supertype's method can differ from its implementation's
    private static boolean isSameSignature(JavaType.Method a, JavaType.Method b) {
        return a.getName().equals(b.getName()) && a.getParameterTypes().size() == b.getParameterTypes().size();
    }

    // Without the parameter types, as those of a call have the caller's type arguments in place of the type variables
    private static String key(JavaType.Method method) {
        return method.getDeclaringType().getFullyQualifiedName() + "#" + method.getName() + "/" + method.getParameterTypes().size();
    }
}
