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
package org.openrewrite.java.spring.framework;

import lombok.Getter;
import org.jspecify.annotations.Nullable;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.DeclaresMethod;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.Expression;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.TypeUtils;

import java.util.concurrent.atomic.AtomicBoolean;

import static java.util.Collections.singletonList;

public class RemoveWebRequestFromInitBinder extends Recipe {
    private static final String WEB_BINDING_INITIALIZER = "org.springframework.web.bind.support.WebBindingInitializer";
    private static final String WEB_DATA_BINDER = "org.springframework.web.bind.WebDataBinder";
    private static final String WEB_REQUEST = "org.springframework.web.context.request.WebRequest";

    private static final MethodMatcher INIT_BINDER_WITH_REQUEST = new MethodMatcher(
            WEB_BINDING_INITIALIZER + " initBinder(" + WEB_DATA_BINDER + ", " + WEB_REQUEST + ")", true);
    private static final MethodMatcher INIT_BINDER = new MethodMatcher(
            WEB_BINDING_INITIALIZER + " initBinder(" + WEB_DATA_BINDER + ")", true);

    @Getter
    final String displayName = "Remove the `WebRequest` from `WebBindingInitializer.initBinder`";

    @Getter
    final String description = "Spring Framework 5.0 added `WebBindingInitializer.initBinder(WebDataBinder)` to replace " +
            "`initBinder(WebDataBinder, WebRequest)`, which Spring Framework 6.0 removed. " +
            "Implementations that use the `WebRequest` are left as they are.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(Preconditions.or(
                new UsesMethod<>(INIT_BINDER_WITH_REQUEST),
                new DeclaresMethod<>(INIT_BINDER_WITH_REQUEST)
        ), new JavaIsoVisitor<ExecutionContext>() {
            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                J.MethodInvocation m = super.visitMethodInvocation(method, ctx);
                if (!INIT_BINDER_WITH_REQUEST.matches(m)) {
                    return m;
                }
                Expression request = m.getArguments().get(1);
                JavaType.FullyQualified requestType = TypeUtils.asFullyQualified(request.getType());
                if (requestType != null) {
                    maybeRemoveImport(requestType);
                }
                JavaType.Method type = withoutRequest(m.getMethodType());
                return m.withArguments(singletonList(m.getArguments().get(0)))
                        .withMethodType(type)
                        .withName(m.getName().withType(type));
            }

            @Override
            public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration method, ExecutionContext ctx) {
                J.MethodDeclaration m = super.visitMethodDeclaration(method, ctx);
                J.ClassDeclaration enclosing = getCursor().firstEnclosing(J.ClassDeclaration.class);
                if (enclosing == null || !INIT_BINDER_WITH_REQUEST.matches(m, enclosing) ||
                    declaresInitBinder(enclosing.getType()) || usesParameter(m, 1)) {
                    return m;
                }
                maybeRemoveImport(WEB_REQUEST);
                JavaType.Method type = withoutRequest(m.getMethodType());
                return m.withParameters(singletonList(m.getParameters().get(0)))
                        .withMethodType(type)
                        .withName(m.getName().withType(type));
            }

            private boolean declaresInitBinder(JavaType.@Nullable FullyQualified type) {
                if (type != null) {
                    for (JavaType.Method method : type.getMethods()) {
                        if (INIT_BINDER.matches(method)) {
                            return true;
                        }
                    }
                }
                return false;
            }

            private boolean usesParameter(J.MethodDeclaration method, int index) {
                if (method.getBody() == null) {
                    return false;
                }
                String name = ((J.VariableDeclarations) method.getParameters().get(index)).getVariables().get(0).getSimpleName();
                return new JavaIsoVisitor<AtomicBoolean>() {
                    @Override
                    public J.Identifier visitIdentifier(J.Identifier identifier, AtomicBoolean used) {
                        if (name.equals(identifier.getSimpleName())) {
                            used.set(true);
                        }
                        return identifier;
                    }
                }.reduce(method.getBody(), new AtomicBoolean()).get();
            }

            private JavaType.@Nullable Method withoutRequest(JavaType.@Nullable Method type) {
                return type == null ? null : type
                        .withParameterNames(singletonList(type.getParameterNames().get(0)))
                        .withParameterTypes(singletonList(type.getParameterTypes().get(0)));
            }
        });
    }
}
