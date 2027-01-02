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
import org.openrewrite.*;
import org.openrewrite.java.JavaVisitor;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.*;
import org.openrewrite.marker.Markers;

import static java.util.Collections.emptyList;

public class UseObjectUtilsIsEmpty extends Recipe {

    private static final MethodMatcher STRING_UTILS_IS_EMPTY =
            new MethodMatcher("org.springframework.util.StringUtils isEmpty(Object)");

    @Getter
    final String displayName = "Use `ObjectUtils#isEmpty(Object)`";

    @Getter
    final String description = "`StringUtils#isEmpty(Object)` was deprecated in 5.3.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(new UsesMethod<>(STRING_UTILS_IS_EMPTY), new JavaVisitor<ExecutionContext>() {
            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                J.MethodInvocation mi = (J.MethodInvocation) super.visitMethodInvocation(method, ctx);
                if (!STRING_UTILS_IS_EMPTY.matches(mi)) {
                    return mi;
                }
                if (!bothGiveTheSameAnswer(mi)) {
                    return mi;
                }

                maybeRemoveImport("org.springframework.util.StringUtils");
                maybeAddImport("org.springframework.util.ObjectUtils");

                JavaType.Method methodType = mi.getMethodType();
                if (methodType != null) {
                    // The name of a statically imported call carries the method type too
                    JavaType.Method objectUtilsIsEmpty = methodType.withDeclaringType(
                            JavaType.ShallowClass.build("org.springframework.util.ObjectUtils"));
                    mi = mi.withMethodType(objectUtilsIsEmpty).withName(mi.getName().withType(objectUtilsIsEmpty));
                }
                // Also qualifies a statically imported or fully qualified call with the imported `ObjectUtils`
                return mi.withSelect(new J.Identifier(Tree.randomId(),
                        mi.getSelect() == null ? Space.EMPTY : mi.getSelect().getPrefix(), Markers.EMPTY, emptyList(),
                        "ObjectUtils", JavaType.buildType("org.springframework.util.ObjectUtils"), null));
            }

            /**
             * `StringUtils#isEmpty(Object)` is true for `null` and `""` alone, where `ObjectUtils#isEmpty(Object)` is
             * also true for any other empty `CharSequence`, and for an empty array, `Collection`, `Map` or `Optional`.
             * So the declared type of the argument has to rule those out, which `Object` or an interface does not.
             */
            private boolean bothGiveTheSameAnswer(J.MethodInvocation mi) {
                JavaType argType = mi.getArguments().get(0).getType();
                if (TypeUtils.isString(argType) || argType instanceof JavaType.Primitive) {
                    return true;
                }
                return argType instanceof JavaType.FullyQualified &&
                        ((JavaType.FullyQualified) argType).hasFlags(Flag.Final) &&
                        !TypeUtils.isAssignableTo("java.lang.CharSequence", argType) &&
                        !TypeUtils.isAssignableTo("java.util.Collection", argType) &&
                        !TypeUtils.isAssignableTo("java.util.Map", argType) &&
                        !TypeUtils.isAssignableTo("java.util.Optional", argType);
            }
        });
    }
}
