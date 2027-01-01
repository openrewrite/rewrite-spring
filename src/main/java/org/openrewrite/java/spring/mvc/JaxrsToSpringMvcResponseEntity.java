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
package org.openrewrite.java.spring.mvc;

import lombok.EqualsAndHashCode;
import lombok.Value;
import org.jspecify.annotations.Nullable;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.ChangeType;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.tree.Expression;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.Space;
import org.openrewrite.java.tree.TypeUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static java.util.Collections.*;
import static java.util.Objects.requireNonNull;

@Value
@EqualsAndHashCode(callSuper = false)
public class JaxrsToSpringMvcResponseEntity extends Recipe {

    String displayName = "Migrate JAX-RS Response to Spring MVC ResponseEntity";
    String description = "Replaces all JAX-RS Response with Spring MVC ResponseEntity.";

    private static final MethodMatcher BUILD_MATCHER = new MethodMatcher("*.ws.rs.core.Response$ResponseBuilder build()");
    private static final MethodMatcher OK_MATCHER = new MethodMatcher("*.ws.rs.core.Response ok(..)");
    private static final MethodMatcher ENTITY_MATCHER = new MethodMatcher("*.ws.rs.core.Response$ResponseBuilder entity(..)");

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(new UsesType<>("*.ws.rs.core.Response", true), new JavaIsoVisitor<ExecutionContext>() {
            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation methodInv, ExecutionContext ctx) {
                if (BUILD_MATCHER.matches(methodInv)) {
                    List<J.MethodInvocation> chain = new ArrayList<>();
                    J.MethodInvocation current = methodInv;
                    while (current != null) {
                        chain.add(current);
                        current = current.getSelect() instanceof J.MethodInvocation ? (J.MethodInvocation) current.getSelect() : null;
                    }
                    reverse(chain);
                    Expression body = null;
                    J.MethodInvocation rebuilt = chain.get(0);
                    if (OK_MATCHER.matches(rebuilt) && !rebuilt.getArguments().isEmpty() && !(rebuilt.getArguments().get(0) instanceof J.Empty)) {
                        if (rebuilt.getArguments().size() > 1) {
                            // `ResponseEntity.ok(..)` takes no media type
                            J.MethodInvocation withMediaType = withMediaType(rebuilt, ctx);
                            if (withMediaType == null) {
                                return super.visitMethodInvocation(methodInv, ctx);
                            }
                            body = rebuilt.getArguments().get(0);
                            rebuilt = withMediaType;
                        } else if (chain.size() > 2) {
                            body = rebuilt.getArguments().get(0);
                            rebuilt = withoutArguments(rebuilt);
                        } else {
                            return rebuilt.withPrefix(methodInv.getPrefix());
                        }
                    } else if ("serverError".equals(rebuilt.getSimpleName())) {
                        rebuilt = rebuilt.withName(rebuilt.getName().withSimpleName("internalServerError"));
                    }
                    for (J.MethodInvocation c : chain.subList(1, chain.size())) {
                        if (BUILD_MATCHER.matches(c) && body != null) {
                            c = c.withName(c.getName().withSimpleName("body")).withArguments(singletonList(body));
                        }
                        if (ENTITY_MATCHER.matches(c)) {
                            body = c.getArguments().get(0);
                        } else {
                            rebuilt = c.withSelect(rebuilt);
                        }
                    }
                    return rebuilt;
                }
                return super.visitMethodInvocation(methodInv, ctx);
            }

            /**
             * @return `ok().header("Content-Type", mediaType)` for `ok(entity, mediaType)`, or `null` for a `Variant`.
             */
            private J.@Nullable MethodInvocation withMediaType(J.MethodInvocation ok, ExecutionContext ctx) {
                Expression mediaType = ok.getArguments().get(1);
                String response = requireNonNull(ok.getMethodType()).getDeclaringType().getFullyQualifiedName();
                String mediaTypeClass = response.replace(".Response", ".MediaType");
                String value;
                if (TypeUtils.isString(mediaType.getType())) {
                    value = "#{any(java.lang.String)}";
                } else if (TypeUtils.isOfClassType(mediaType.getType(), mediaTypeClass)) {
                    value = "#{any(" + mediaTypeClass + ")}.toString()";
                } else {
                    return null;
                }
                J.MethodInvocation header = JavaTemplate.builder("#{any(" + response + ".ResponseBuilder)}.header(\"Content-Type\", " + value + ")")
                        .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx, "javax.ws.rs-api-2", "jakarta.ws.rs-api-4"))
                        .build()
                        .apply(getCursor(), ((J.MethodInvocation) getCursor().getValue()).getCoordinates().replace(),
                                withoutArguments(ok), mediaType.withPrefix(Space.EMPTY));
                return header.withPrefix(Space.EMPTY);
            }

            private J.MethodInvocation withoutArguments(J.MethodInvocation ok) {
                JavaType.Method type = requireNonNull(ok.getMethodType())
                        .withParameterNames(emptyList())
                        .withParameterTypes(emptyList());
                return ok.withArguments(emptyList()).withMethodType(type).withName(ok.getName().withType(type));
            }
        });
    }

    @Override
    public List<Recipe> getRecipeList() {
        return Arrays.asList(
                new ChangeType("javax.ws.rs.core.Response.Status", "org.springframework.http.HttpStatus", true),
                new ChangeType("jakarta.ws.rs.core.Response.Status", "org.springframework.http.HttpStatus", true),
                new ChangeType("javax.ws.rs.core.Response.ResponseBuilder", "org.springframework.http.ResponseEntity.BodyBuilder", true),
                new ChangeType("jakarta.ws.rs.core.Response.ResponseBuilder", "org.springframework.http.ResponseEntity.BodyBuilder", true),
                new ChangeType("javax.ws.rs.core.Response", "org.springframework.http.ResponseEntity", true),
                new ChangeType("jakarta.ws.rs.core.Response", "org.springframework.http.ResponseEntity", true));
    }
}
