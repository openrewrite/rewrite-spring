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
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.JavaVisitor;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.tree.*;

public class MigrateHandlerInterceptor extends Recipe {

    private static final String HANDLER_INTERCEPTOR_ADAPTER = "org.springframework.web.servlet.handler.HandlerInterceptorAdapter";
    private static final String HANDLER_INTERCEPTOR_INTERFACE = "org.springframework.web.servlet.HandlerInterceptor";
    private static final String ASYNC_HANDLER_INTERCEPTOR_INTERFACE = "org.springframework.web.servlet.AsyncHandlerInterceptor";

    private static final MethodMatcher PRE_HANDLE = new MethodMatcher("org.springframework.web.servlet.HandlerInterceptor preHandle(..)", true);
    private static final MethodMatcher POST_HANDLE = new MethodMatcher("org.springframework.web.servlet.HandlerInterceptor postHandle(..)", true);
    private static final MethodMatcher AFTER_COMPLETION = new MethodMatcher("org.springframework.web.servlet.HandlerInterceptor afterCompletion(..)", true);
    private static final MethodMatcher AFTER_CONCURRENT_HANDLING_STARTED = new MethodMatcher("org.springframework.web.servlet.AsyncHandlerInterceptor afterConcurrentHandlingStarted(..)", true);

    @Getter
    final String displayName = "Migrate `HandlerInterceptorAdapter` to `HandlerInterceptor`";

    @Getter
    final String description = "Deprecated as of 5.3 in favor of implementing `HandlerInterceptor` and/or `AsyncHandlerInterceptor`.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(new UsesType<>(HANDLER_INTERCEPTOR_ADAPTER, false), new JavaVisitor<ExecutionContext>() {
            @Override
            public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                J.ClassDeclaration cd = (J.ClassDeclaration) super.visitClassDeclaration(classDecl, ctx);
                if (cd.getExtends() == null || !TypeUtils.isOfClassType(cd.getExtends().getType(), HANDLER_INTERCEPTOR_ADAPTER)) {
                    return cd;
                }

                TypeTree handlerInterceptor = interceptorInterface(cd.getBody());
                cd = cd.withExtends(null).withImplements(ListUtils.concat(cd.getImplements(), handlerInterceptor));
                return autoFormat(cd, handlerInterceptor, ctx, getCursor().getParentOrThrow());
            }

            @Override
            public J visitNewClass(J.NewClass newClass, ExecutionContext ctx) {
                J.NewClass nc = (J.NewClass) super.visitNewClass(newClass, ctx);
                if (nc.getBody() == null || nc.getClazz() == null ||
                    !TypeUtils.isOfClassType(nc.getClazz().getType(), HANDLER_INTERCEPTOR_ADAPTER)) {
                    return nc;
                }
                return nc.withClazz(interceptorInterface(nc.getBody()).withPrefix(nc.getClazz().getPrefix()));
            }

            private TypeTree interceptorInterface(J.Block body) {
                String interfaceName = overridesAfterConcurrentHandlingStarted(body) ?
                        ASYNC_HANDLER_INTERCEPTOR_INTERFACE : HANDLER_INTERCEPTOR_INTERFACE;
                maybeRemoveImport(HANDLER_INTERCEPTOR_ADAPTER);
                maybeAddImport(interfaceName);
                JavaType.ShallowClass interfaceType = JavaType.ShallowClass.build(interfaceName);
                return TypeTree.build(interfaceType.getClassName()).withType(interfaceType);
            }

            private boolean overridesAfterConcurrentHandlingStarted(J.Block body) {
                for (Statement statement : body.getStatements()) {
                    if (statement instanceof J.MethodDeclaration &&
                            AFTER_CONCURRENT_HANDLING_STARTED.matches(((J.MethodDeclaration) statement).getMethodType())) {
                        return true;
                    }
                }
                return false;
            }

            @Override
            public @Nullable J visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                J.MethodInvocation mi = (J.MethodInvocation) super.visitMethodInvocation(method, ctx);
                // Before Spring 5.3 the adapter declares these methods itself, so the calls resolve to it
                if (mi.getMethodType() != null &&
                        (TypeUtils.isOfClassType(mi.getMethodType().getDeclaringType(), HANDLER_INTERCEPTOR_INTERFACE) ||
                                TypeUtils.isOfClassType(mi.getMethodType().getDeclaringType(), ASYNC_HANDLER_INTERCEPTOR_INTERFACE) ||
                                TypeUtils.isOfClassType(mi.getMethodType().getDeclaringType(), HANDLER_INTERCEPTOR_ADAPTER)) &&
                        mi.getSelect() instanceof J.Identifier && "super".equals(((J.Identifier) mi.getSelect()).getSimpleName())) {
                    if (PRE_HANDLE.matches(mi)) {
                        // No need to call super for the hardcoded `true` return value there
                        return JavaTemplate.apply("true", getCursor(), mi.getCoordinates().replace());
                    }
                    if (POST_HANDLE.matches(mi) || AFTER_COMPLETION.matches(mi) || AFTER_CONCURRENT_HANDLING_STARTED.matches(mi)) {
                        return null; // No need to call super for empty methods there
                    }
                }
                return mi;
            }
        });
    }
}
