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
package org.openrewrite.java.spring.security6;

import lombok.Getter;
import org.jspecify.annotations.Nullable;
import org.openrewrite.*;
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.*;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static java.util.Collections.emptyList;

public class PermitNonRequestDispatches extends Recipe {

    private static final String DISPATCHER_TYPE = "jakarta.servlet.DispatcherType";
    private static final String CONFIGURERS = "org.springframework.security.config.annotation.web.configurers.";
    private static final String AUTHORIZED_URL = CONFIGURERS + "AuthorizeHttpRequestsConfigurer$AuthorizedUrl";
    private static final String DONE = "PERMIT_NON_REQUEST_DISPATCHES_DONE";

    private static final MethodMatcher AUTHORIZE_HTTP_REQUESTS = new MethodMatcher(
            "org.springframework.security.config.annotation.web.builders.HttpSecurity authorizeHttpRequests(..)");

    // Calls that show the application already decided which dispatcher types are authorized
    private static final List<MethodMatcher> DISPATCHER_TYPE_CHOICES = Arrays.asList(
            new MethodMatcher("org.springframework.security.config.annotation.web.AbstractRequestMatcherRegistry dispatcherTypeMatchers(..)", true),
            new MethodMatcher(CONFIGURERS + "AuthorizeHttpRequestsConfigurer$AuthorizationManagerRequestMatcherRegistry shouldFilterAllDispatcherTypes(..)"),
            new MethodMatcher(CONFIGURERS + "AuthorizeHttpRequestsConfigurer$AuthorizationManagerRequestMatcherRegistry filterAllDispatcherTypes(..)"));

    private static final MethodMatcher PERMIT_ALL = new MethodMatcher(CONFIGURERS + "*..*AuthorizedUrl permitAll()", true);
    private static final MethodMatcher ANY_AUTHORIZED_URL_RULE = new MethodMatcher(CONFIGURERS + "*..*AuthorizedUrl *(..)", true);

    @Getter
    final String displayName = "Keep `ERROR`, `FORWARD`, `INCLUDE` and `ASYNC` dispatches permitted in `authorizeHttpRequests`";

    @Getter
    final String description = "Spring Security 6.0 authorizes every dispatcher type in `authorizeHttpRequests`, and Spring Boot 3.0 " +
            "registers the security filter chain for all of them. In Spring Security 5.x only the original `REQUEST` dispatch was authorized, " +
            "so an error forwarded to `/error` from a permitted path rendered as the original status, such as a 404. After the upgrade " +
            "that `ERROR` dispatch is denied and becomes a 401, a 403 or a redirect to the login page. This recipe adds " +
            "`dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.INCLUDE, DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()` " +
            "as the first rule, which keeps the Spring Security 5.x behavior. Configurations that already choose their dispatcher types, " +
            "with `dispatcherTypeMatchers` or `shouldFilterAllDispatcherTypes`, and configurations whose every rule is `permitAll()`, are left unchanged.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(new UsesMethod<>(AUTHORIZE_HTTP_REQUESTS), new JavaIsoVisitor<ExecutionContext>() {
            @Override
            public @Nullable J visit(@Nullable Tree tree, ExecutionContext ctx) {
                if (tree instanceof JavaSourceFile &&
                    (!(tree instanceof J.CompilationUnit) || anyMatch((J) tree, DISPATCHER_TYPE_CHOICES))) {
                    return (J) tree;
                }
                return super.visit(tree, ctx);
            }

            @Override
            public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration method, ExecutionContext ctx) {
                // Nothing is denied when every rule permits all, so the dispatcher type does not matter
                if (method.getBody() == null || !restrictsAccess(method.getBody())) {
                    return method;
                }
                return super.visitMethodDeclaration(method, ctx);
            }

            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                J.MethodInvocation m = super.visitMethodInvocation(method, ctx);
                if (getCursor().getNearestMessage(DONE) != null || getCursor().firstEnclosing(J.MethodDeclaration.class) == null) {
                    return m;
                }
                if (AUTHORIZE_HTTP_REQUESTS.matches(m) && m.getArguments().get(0) instanceof J.Empty) {
                    // `http.authorizeHttpRequests()` returns the registry the rules are added to
                    getCursor().putMessageOnFirstEnclosing(J.MethodDeclaration.class, DONE, true);
                    return permitNonRequestDispatches(getCursor(), m, ctx);
                }
                if (m.getSelect() instanceof J.Identifier && isRegistryParameter((J.Identifier) m.getSelect())) {
                    // `authorize -> authorize.requestMatchers(..)...`: the first call on the lambda parameter
                    getCursor().putMessageOnFirstEnclosing(J.MethodDeclaration.class, DONE, true);
                    Cursor selectCursor = new Cursor(getCursor(), m.getSelect());
                    return m.withSelect(permitNonRequestDispatches(selectCursor, m.getSelect(), ctx));
                }
                return m;
            }

            @Override
            public J.Lambda visitLambda(J.Lambda lambda, ExecutionContext ctx) {
                J.Lambda l = super.visitLambda(lambda, ctx);
                J.Identifier registry = registryParameter(l, getCursor());
                if (registry == null || !(l.getBody() instanceof J.Block) || getCursor().getNearestMessage(DONE) != null ||
                    getCursor().firstEnclosing(J.MethodDeclaration.class) == null) {
                    return l;
                }
                // `authorize -> { ... }`: a statement of its own ahead of the others, which may be in a loop or a branch
                getCursor().putMessageOnFirstEnclosing(J.MethodDeclaration.class, DONE, true);
                maybeAddImport(DISPATCHER_TYPE);
                J.Block body = (J.Block) l.getBody();
                J.Block newBody = template(ctx, ";").apply(new Cursor(getCursor(), body), body.getCoordinates().firstStatement(), registry);
                return l.withBody(newBody.withStatements(ListUtils.mapFirst(newBody.getStatements(),
                        s -> withRegistryTypes((J.MethodInvocation) s, registry.getType()))));
            }

            private boolean isRegistryParameter(J.Identifier identifier) {
                Cursor lambdaCursor = getCursor().dropParentUntil(t -> t instanceof J.Lambda || t instanceof J.MethodDeclaration || t == Cursor.ROOT_VALUE);
                if (!(lambdaCursor.getValue() instanceof J.Lambda) || ((J.Lambda) lambdaCursor.getValue()).getBody() instanceof J.Block) {
                    return false;
                }
                J.Identifier registry = registryParameter(lambdaCursor.getValue(), lambdaCursor);
                return registry != null && registry.getSimpleName().equals(identifier.getSimpleName());
            }

            private J.@Nullable Identifier registryParameter(J.Lambda lambda, Cursor lambdaCursor) {
                Object parent = lambdaCursor.getParentTreeCursor().getValue();
                if (!(parent instanceof J.MethodInvocation) || !AUTHORIZE_HTTP_REQUESTS.matches((J.MethodInvocation) parent) ||
                    lambda.getParameters().getParameters().size() != 1) {
                    return null;
                }
                J param = lambda.getParameters().getParameters().get(0);
                return param instanceof J.VariableDeclarations ?
                        ((J.VariableDeclarations) param).getVariables().get(0).getName() :
                        param instanceof J.Identifier ? (J.Identifier) param : null;
            }

            private J.MethodInvocation permitNonRequestDispatches(Cursor cursor, Expression registry, ExecutionContext ctx) {
                maybeAddImport(DISPATCHER_TYPE);
                J.MethodInvocation permitAll = template(ctx, "").apply(cursor, registry.getCoordinates().replace(), registry);
                // Keep the registry expression as it was written, which the template may have reformatted
                J.MethodInvocation dispatcherTypeMatchers = (J.MethodInvocation) permitAll.getSelect();
                permitAll = permitAll.withSelect(dispatcherTypeMatchers.getPadding().withSelect(
                        dispatcherTypeMatchers.getPadding().getSelect().withElement(registry.withPrefix(Space.EMPTY))));
                return withRegistryTypes(permitAll, registry.getType());
            }

            /**
             * The template sees the registry's erased type, so `dispatcherTypeMatchers` returns `Object` there and
             * `permitAll()` is left without a type. Give both the types they have on the application's registry.
             */
            private J.MethodInvocation withRegistryTypes(J.MethodInvocation permitAll, @Nullable JavaType registryType) {
                J.MethodInvocation dispatcherTypeMatchers = (J.MethodInvocation) permitAll.getSelect();
                JavaType.Method matchersType = dispatcherTypeMatchers.getMethodType();
                if (matchersType == null || registryType == null) {
                    return permitAll;
                }
                JavaType.FullyQualified authorizedUrl = JavaType.ShallowClass.build(AUTHORIZED_URL);
                matchersType = matchersType.withReturnType(authorizedUrl);
                JavaType.Method permitAllType = matchersType
                        .withName("permitAll")
                        .withDeclaringType(authorizedUrl)
                        .withReturnType(registryType)
                        .withParameterNames(emptyList())
                        .withParameterTypes(emptyList());
                return permitAll
                        .withSelect(dispatcherTypeMatchers
                                .withMethodType(matchersType)
                                .withName(dispatcherTypeMatchers.getName().withType(matchersType)))
                        .withMethodType(permitAllType)
                        .withName(permitAll.getName().withType(permitAllType));
            }

            private JavaTemplate template(ExecutionContext ctx, String suffix) {
                return JavaTemplate.builder("#{any()}.dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.INCLUDE, DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()" + suffix)
                        .imports(DISPATCHER_TYPE)
                        .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx,
                                "jakarta.servlet-api-6", "spring-core-6", "spring-beans-6", "spring-context-6", "spring-web-6",
                                "spring-security-core-6.0", "spring-security-config-6.0", "spring-security-web-6.0"))
                        .build();
            }
        });
    }

    private static boolean restrictsAccess(J tree) {
        return new JavaIsoVisitor<AtomicBoolean>() {
            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, AtomicBoolean found) {
                if (ANY_AUTHORIZED_URL_RULE.matches(method) && !PERMIT_ALL.matches(method)) {
                    found.set(true);
                    return method;
                }
                return super.visitMethodInvocation(method, found);
            }
        }.reduce(tree, new AtomicBoolean()).get();
    }

    private static boolean anyMatch(J tree, List<MethodMatcher> matchers) {
        return new JavaIsoVisitor<AtomicBoolean>() {
            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, AtomicBoolean found) {
                if (matchers.stream().anyMatch(matcher -> matcher.matches(method))) {
                    found.set(true);
                    return method;
                }
                return super.visitMethodInvocation(method, found);
            }
        }.reduce(tree, new AtomicBoolean()).get();
    }
}
