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
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.*;

import java.util.ArrayList;
import java.util.List;

public class JdbcTemplateObjectArrayArgToVarArgs extends Recipe {
    @Getter
    final String displayName = "Use varargs equivalents for deprecated JdbcTemplate signatures";

    @Getter
    final String description = "`JdbcTemplate` signatures with `Object[]` arguments are deprecated, in favor of their existing varargs equivalents.";

    private static final MethodMatcher QUERY_MAPPER = new MethodMatcher("org.springframework.jdbc.core.JdbcTemplate query(..)");
    private static final MethodMatcher QUERY_FOR_OBJECT_MAPPER = new MethodMatcher("org.springframework.jdbc.core.JdbcTemplate queryForObject(..)");
    private static final MethodMatcher QUERY_FOR_LIST_MAPPER = new MethodMatcher("org.springframework.jdbc.core.JdbcTemplate queryForList(..)");

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(Preconditions.or(new UsesMethod<>(QUERY_MAPPER), new UsesMethod<>(QUERY_FOR_OBJECT_MAPPER), new UsesMethod<>(QUERY_FOR_LIST_MAPPER)), new JdbcTemplateArgsVisitor());
    }

    private static class JdbcTemplateArgsVisitor extends JavaIsoVisitor<ExecutionContext> {
        @Override
        public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
            J.MethodInvocation mi = super.visitMethodInvocation(method, ctx);
            if (QUERY_MAPPER.matches(mi) || QUERY_FOR_OBJECT_MAPPER.matches(mi) || QUERY_FOR_LIST_MAPPER.matches(mi)) {
                List<Expression> args = mi.getArguments();
                if (args.size() == 3 && shouldSwapArgs(args.get(1).getType(), args.get(2).getType())) {
                    Expression sql = args.get(0);
                    Expression rowMapper = args.get(2);
                    Expression arr = args.get(1);

                    List<Expression> newArgs = new ArrayList<>();
                    newArgs.add(sql);
                    newArgs.add(rowMapper.withPrefix(arr.getPrefix()));

                    if (arr instanceof J.NewArray && ((J.NewArray) arr).getInitializer() != null &&
                            !mustStayInArray(((J.NewArray) arr).getInitializer())) {
                        newArgs.addAll(ListUtils.mapFirst(((J.NewArray) arr).getInitializer(),
                                first -> first.getPrefix().getWhitespace().isEmpty() ? first.withPrefix(Space.SINGLE_SPACE) : first));
                    } else {
                        newArgs.add(arr);
                    }

                    mi = mi.withArguments(newArgs).withMethodType(varArgsOverload(mi, newArgs));
                }
            }
            return mi;
        }

        // Without its array, a lone `null` or array of objects would become the varargs array itself, and an empty
        // initializer would leave an empty argument
        private boolean mustStayInArray(List<Expression> elements) {
            if (elements.size() != 1) {
                return false;
            }
            JavaType type = elements.get(0).getType();
            return elements.get(0) instanceof J.Empty || type == null || type == JavaType.Primitive.Null ||
                    type instanceof JavaType.Array && !(((JavaType.Array) type).getElemType() instanceof JavaType.Primitive);
        }

        private JavaType.@Nullable Method varArgsOverload(J.MethodInvocation mi, List<Expression> newArgs) {
            JavaType.Method type = mi.getMethodType();
            if (type == null) {
                return null;
            }
            // The `Object[]` overload is replaced by the varargs overload with the same name and leading parameters
            JavaType.Method found = null;
            for (JavaType.Method candidate : type.getDeclaringType().getMethods()) {
                List<JavaType> params = candidate.getParameterTypes();
                if (!candidate.getName().equals(type.getName()) || params.size() != 3 ||
                    !(params.get(2) instanceof JavaType.Array) ||
                    !TypeUtils.isOfClassType(((JavaType.Array) params.get(2)).getElemType(), "java.lang.Object") ||
                    !isAssignable(params.get(0), newArgs.get(0)) || !isAssignable(params.get(1), newArgs.get(1))) {
                    continue;
                }
                if (found != null) {
                    return type;
                }
                found = candidate;
            }
            return found == null ? type : found.withReturnType(type.getReturnType());
        }

        private boolean isAssignable(JavaType parameter, Expression argument) {
            JavaType.FullyQualified erasure = TypeUtils.asFullyQualified(parameter);
            return erasure != null && TypeUtils.isAssignableTo(erasure.getFullyQualifiedName(), argument.getType());
        }

        private boolean shouldSwapArgs(@Nullable JavaType arg1, @Nullable JavaType arg2) {
            return arg1 instanceof JavaType.Array && (
                    (arg2 instanceof JavaType.Parameterized && ((JavaType.Parameterized) arg2).getTypeParameters().get(0) instanceof JavaType.Class) ||
                            TypeUtils.isOfClassType(arg2, "org.springframework.jdbc.core.RowMapper") ||
                            TypeUtils.isOfClassType(arg2, "org.springframework.jdbc.core.ResultSetExtractor") ||
                            TypeUtils.isOfClassType(arg2, "org.springframework.jdbc.core.RowCallbackHandler")

            );
        }
    }
}
