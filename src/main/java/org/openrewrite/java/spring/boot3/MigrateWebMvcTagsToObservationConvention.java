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
package org.openrewrite.java.spring.boot3;

import lombok.Getter;
import org.jspecify.annotations.Nullable;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.*;
import org.openrewrite.java.search.DeclaresMethod;
import org.openrewrite.java.search.FindImplementations;
import org.openrewrite.java.tree.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import static java.util.Collections.nCopies;

public class MigrateWebMvcTagsToObservationConvention extends Recipe {

    private static final String DEFAULTSERVERREQUESTOBSERVATIONCONVENTION_FQ = "org.springframework.http.server.observation.DefaultServerRequestObservationConvention";
    private static final String HTTPSERVLETREQUEST_FQ = "jakarta.servlet.http.HttpServletRequest";
    private static final String HTTPSERVLETRESPONSE_FQ = "jakarta.servlet.http.HttpServletResponse";
    private static final String KEYVALUE_FQ = "io.micrometer.common.KeyValue";
    private static final String KEYVALUES_FQ = "io.micrometer.common.KeyValues";
    private static final String SERVERREQUESTOBSERVATIONCONVENTION_FQ = "org.springframework.http.server.observation.ServerRequestObservationContext";
    private static final String TAG_FQ = "io.micrometer.core.instrument.Tag";
    private static final String TAGS_FQ = "io.micrometer.core.instrument.Tags";
    private static final String WEBMVCTAGS_FQ = "org.springframework.boot.actuate.metrics.web.servlet.WebMvcTags";
    private static final String WEBMVCTAGSPROVIDER_FQ = "org.springframework.boot.actuate.metrics.web.servlet.WebMvcTagsProvider";
    private static final MethodMatcher GET_TAGS = new MethodMatcher("* getTags(jakarta.servlet.http.HttpServletRequest, jakarta.servlet.http.HttpServletResponse, java.lang.Object, java.lang.Throwable)");
    private static final MethodMatcher GET_LONG_REQUEST_TAGS = new MethodMatcher("* getLongRequestTags(jakarta.servlet.http.HttpServletRequest, java.lang.Object)");
    private static final MethodMatcher GET_HIGH_CARD_KEY_VALUES = new MethodMatcher("* getHighCardinalityKeyValues(org.springframework.http.server.observation.ServerRequestObservationContext)");
    private static final MethodMatcher TAG_OF = new MethodMatcher("io.micrometer.core.instrument.Tag of(java.lang.String, java.lang.String)");
    private static final MethodMatcher TAGS_AND_STRING_STRING = new MethodMatcher("io.micrometer.core.instrument.Tags and(java.lang.String, java.lang.String)");
    private static final MethodMatcher TAGS_AND_STRING_ARRAY = new MethodMatcher("io.micrometer.core.instrument.Tags and(java.lang.String[])");
    private static final MethodMatcher TAGS_AND_TAG_ARRAY = new MethodMatcher("io.micrometer.core.instrument.Tags and(io.micrometer.core.instrument.Tag[])");
    private static final MethodMatcher TAGS_AND_TAG_ITERABLE = new MethodMatcher("io.micrometer.core.instrument.Tags and(java.lang.Iterable)");
    private static final MethodMatcher TAGS_OF_STRING_STRING = new MethodMatcher("io.micrometer.core.instrument.Tags of(java.lang.String, java.lang.String)");
    private static final MethodMatcher TAGS_OF_STRING_ARRAY = new MethodMatcher("io.micrometer.core.instrument.Tags of(java.lang.String[])");
    private static final MethodMatcher TAGS_OF_TAG_ARRAY = new MethodMatcher("io.micrometer.core.instrument.Tags of(io.micrometer.core.instrument.Tag[])");
    private static final MethodMatcher TAGS_OF_TAG_ITERABLE = new MethodMatcher("io.micrometer.core.instrument.Tags of(java.lang.Iterable)");
    private static final MethodMatcher TAGS_AND_ANY = new MethodMatcher("io.micrometer.core.instrument.Tags and(..)");
    private static final MethodMatcher TAGS_EMPTY = new MethodMatcher("io.micrometer.core.instrument.Tags empty()");
    private static final MethodMatcher EMPTY_LIST = new MethodMatcher("java.util.Collections empty*()");
    private static final MethodMatcher TAGS_OF_ANY = new MethodMatcher("io.micrometer.core.instrument.Tags of(..)");

    @Getter
    final String displayName = "Migrate `WebMvcTagsProvider` to `DefaultServerRequestObservationConvention`";

    @Getter
    final String description = "Migrate `WebMvcTagsProvider` to `DefaultServerRequestObservationConvention` as part of Spring Boot 3.2 removals.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(
                Preconditions.and(
                        new FindImplementations(WEBMVCTAGSPROVIDER_FQ).getVisitor(),
                        Preconditions.not(new DeclaresMethod<>(GET_LONG_REQUEST_TAGS)
                        )),
                new JavaVisitor<ExecutionContext>() {
                    @Override
                    public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                        if (!TypeUtils.isAssignableTo(WEBMVCTAGSPROVIDER_FQ, classDecl.getType())) {
                            return (J.ClassDeclaration) super.visitClassDeclaration(classDecl, ctx);
                        }
                        J.MethodDeclaration getTagsMethod = null;
                        Statement droppedLastStatement = null;
                        List<Statement> getTagsBodyStatements = new ArrayList<>();
                        for (Statement stmt : classDecl.getBody().getStatements()) {
                            if (stmt instanceof J.MethodDeclaration) {
                                J.MethodDeclaration md = (J.MethodDeclaration) stmt;
                                if (GET_TAGS.matches(md, classDecl)) {
                                    getTagsMethod = md;
                                    if (getTagsMethod.getBody() != null) {
                                        getTagsBodyStatements.addAll(getTagsMethod.getBody().getStatements().subList(0, getTagsMethod.getBody().getStatements().size() - 1));
                                        Statement ret = getTagsMethod.getBody().getStatements().get(getTagsMethod.getBody().getStatements().size() - 1);
                                        if (ret instanceof J.Return && ((J.Return) ret).getExpression() instanceof J.MethodInvocation &&
                                            TAGS_OF_ANY.matches(((J.Return) ret).getExpression())) {
                                            getTagsBodyStatements.add((Statement) ((J.Return) ret).getExpression());
                                        } else {
                                            droppedLastStatement = ret;
                                        }
                                        break;
                                    }

                                }
                            }
                        }

                        if (droppedLastStatement != null && !returnsLocalTagsOrNothing(droppedLastStatement) || hasChainedTags(getTagsBodyStatements)) {
                            // Better code that no longer compiles than an observation convention without some of the tags
                            return classDecl;
                        }
                        String tmpl = "class " + classDecl.getSimpleName() + " extends DefaultServerRequestObservationConvention {\n" +
                                "    @Override\n" +
                                "    public KeyValues getHighCardinalityKeyValues(ServerRequestObservationContext context) {\n" +
                                "        KeyValues values = super.getHighCardinalityKeyValues(context);\n" +
                                "        return values;" +
                                "    }\n" +
                                "}";
                        J.ClassDeclaration newClassDeclaration = JavaTemplate.builder(tmpl)
                                .contextSensitive()
                                .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx,
                                        "micrometer-commons-1.11.+",
                                        "spring-web-6.+",
                                        "jakarta.servlet-api"))
                                .imports(DEFAULTSERVERREQUESTOBSERVATIONCONVENTION_FQ, KEYVALUES_FQ, HTTPSERVLETREQUEST_FQ, HTTPSERVLETRESPONSE_FQ, SERVERREQUESTOBSERVATIONCONVENTION_FQ)
                                .build()
                                .apply(getCursor(), classDecl.getCoordinates().replace());

                        J.ClassDeclaration finalNewClassDeclaration = newClassDeclaration;
                        final J.MethodDeclaration finalGetTagsMethod = getTagsMethod;
                        newClassDeclaration = newClassDeclaration
                                .withId(classDecl.getId())
                                .withLeadingAnnotations(classDecl.getLeadingAnnotations())
                                .withModifiers(classDecl.getModifiers())
                                .withPrefix(classDecl.getPrefix())
                                .withBody(newClassDeclaration.getBody().withStatements(ListUtils.map(classDecl.getBody().getStatements(), stmt -> {
                                    if (stmt.equals(finalGetTagsMethod)) {
                                        J.MethodDeclaration md = (J.MethodDeclaration) finalNewClassDeclaration.getBody().getStatements().get(0);
                                        md = md.withPrefix(stmt.getPrefix());
                                        return md.withBody(md.getBody().withStatements(ListUtils.insertAll(md.getBody().getStatements(), md.getBody().getStatements().size() - 1, getTagsBodyStatements)));
                                    }
                                    return stmt;
                                })));
                        maybeRemoveImport(HTTPSERVLETREQUEST_FQ);
                        maybeRemoveImport(HTTPSERVLETRESPONSE_FQ);
                        maybeRemoveImport(TAG_FQ);
                        maybeRemoveImport(TAGS_FQ);
                        maybeRemoveImport(WEBMVCTAGS_FQ);
                        maybeRemoveImport(WEBMVCTAGSPROVIDER_FQ);
                        if (droppedLastStatement != null) {
                            maybeRemoveImportsOf(droppedLastStatement);
                        }
                        maybeAddImport(DEFAULTSERVERREQUESTOBSERVATIONCONVENTION_FQ);
                        maybeAddImport(KEYVALUE_FQ);
                        maybeAddImport(KEYVALUES_FQ);
                        maybeAddImport(SERVERREQUESTOBSERVATIONCONVENTION_FQ);
                        updateCursor(newClassDeclaration);
                        return (J.ClassDeclaration) super.visitClassDeclaration(newClassDeclaration, ctx);
                    }

                    private boolean returnsLocalTagsOrNothing(Statement last) {
                        if (!(last instanceof J.Return)) {
                            return false;
                        }
                        Expression returned = ((J.Return) last).getExpression();
                        if (returned instanceof J.Identifier) {
                            JavaType.Variable variable = ((J.Identifier) returned).getFieldType();
                            return variable != null && variable.getOwner() instanceof JavaType.Method &&
                                   TypeUtils.isOfClassType(variable.getType(), TAGS_FQ);
                        }
                        return EMPTY_LIST.matches(returned) || TAGS_EMPTY.matches(returned);
                    }

                    private boolean hasChainedTags(List<Statement> statements) {
                        AtomicBoolean chained = new AtomicBoolean();
                        for (Statement statement : statements) {
                            new JavaIsoVisitor<AtomicBoolean>() {
                                @Override
                                public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, AtomicBoolean found) {
                                    if (TAGS_AND_ANY.matches(method) && method.getSelect() instanceof J.MethodInvocation) {
                                        found.set(true);
                                    }
                                    return super.visitMethodInvocation(method, found);
                                }
                            }.visit(statement, chained);
                        }
                        return chained.get();
                    }

                    private void maybeRemoveImportsOf(J dropped) {
                        Set<String> referenced = new JavaIsoVisitor<Set<String>>() {
                            @Override
                            public @Nullable JavaType visitType(@Nullable JavaType javaType, Set<String> names) {
                                if (javaType instanceof JavaType.FullyQualified) {
                                    names.add(((JavaType.FullyQualified) javaType).getFullyQualifiedName());
                                } else if (javaType instanceof JavaType.Method && ((JavaType.Method) javaType).hasFlags(Flag.Static)) {
                                    JavaType.Method method = (JavaType.Method) javaType;
                                    names.add(method.getDeclaringType().getFullyQualifiedName() + "." + method.getName());
                                }
                                return javaType;
                            }
                        }.reduce(dropped, new HashSet<>());
                        for (String name : referenced) {
                            maybeRemoveImport(name);
                        }
                    }

                    @Override
                    public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration method, ExecutionContext ctx) {
                        J.MethodDeclaration m = (J.MethodDeclaration) super.visitMethodDeclaration(method, ctx);
                        J.ClassDeclaration cd = getCursor().firstEnclosing(J.ClassDeclaration.class);
                        if (cd != null && GET_HIGH_CARD_KEY_VALUES.matches(m, cd)) {
                            J.VariableDeclarations methodParam = (J.VariableDeclarations) m.getParameters().get(0);
                            J.Identifier methodParamIdentifier = methodParam.getVariables().get(0).getName();
                            Boolean addHttpServletResponse = getCursor().pollMessage("addHttpServletResponse");
                            Boolean addHttpServletRequest = getCursor().pollMessage("addHttpServletRequest");
                            if (Boolean.TRUE.equals(addHttpServletResponse) && m.getBody() != null) {
                                m = JavaTemplate.builder("HttpServletResponse response = #{any()}.getResponse();")
                                        .imports(HTTPSERVLETRESPONSE_FQ)
                                        .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx,
                                                "jakarta.servlet-api",
                                                "spring-web-6.+",
                                                "micrometer-observation-1.11.+"))
                                        .build()
                                        .apply(updateCursor(m), m.getBody().getCoordinates().firstStatement(), methodParamIdentifier);
                            }
                            if (Boolean.TRUE.equals(addHttpServletRequest) && m.getBody() != null) {
                                m = JavaTemplate.builder("HttpServletRequest request = #{any()}.getCarrier();")
                                        .imports(HTTPSERVLETREQUEST_FQ)
                                        .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx,
                                                "jakarta.servlet-api",
                                                "spring-web-6.+",
                                                "micrometer-observation-1.11.+"))
                                        .build()
                                        .apply(updateCursor(m), m.getBody().getCoordinates().firstStatement(), methodParamIdentifier);
                            }
                        }
                        return m;
                    }

                    @Override
                    public Statement visitStatement(Statement statement, ExecutionContext ctx) {
                        Statement s = (Statement) super.visitStatement(statement, ctx);
                        if (s instanceof J.VariableDeclarations) {
                            J.VariableDeclarations vd = (J.VariableDeclarations) s;
                            if (TypeUtils.isOfType(vd.getType(), JavaType.buildType(TAGS_FQ))) {
                                if (vd.getVariables().get(0).getInitializer() != null) {
                                    return refactorTagsUsage(ctx, vd.getCoordinates(), (J.MethodInvocation) vd.getVariables().get(0).getInitializer(), vd);
                                }
                            }
                            return vd;
                        }
                        if (s instanceof J.Assignment) {
                            J.Assignment a = (J.Assignment) s;
                            if (TypeUtils.isOfType(a.getType(), JavaType.buildType(TAGS_FQ))) {
                                return refactorTagsUsage(ctx, a.getCoordinates(), (J.MethodInvocation) a.getAssignment(), a);
                            }
                            return a;
                        }
                        if (s instanceof J.MethodInvocation) {
                            J.MethodInvocation mi = (J.MethodInvocation) s;
                            if (TAGS_OF_ANY.matches(mi)) {
                                return refactorTagsUsage(ctx, mi.getCoordinates(), mi, mi);
                            }
                        }
                        return s;
                    }

                    private Statement refactorTagsUsage(ExecutionContext ctx, CoordinateBuilder.Statement coords, J.MethodInvocation init, Statement original) {
                        J.MethodDeclaration insideMethod = getCursor().firstEnclosing(J.MethodDeclaration.class);
                        if (insideMethod != null && insideMethod.getBody() != null) {
                            J.Identifier returnIdentifier = (J.Identifier) ((J.Return) insideMethod.getBody().getStatements().get(insideMethod.getBody().getStatements().size() - 1)).getExpression();

                            if (returnIdentifier != null) {
                                if (TAGS_AND_STRING_STRING.matches(init) || TAGS_OF_STRING_STRING.matches(init)) {
                                    J.MethodInvocation createKeyValue = JavaTemplate.builder("KeyValue.of(#{any(java.lang.String)}, #{any(java.lang.String)})")
                                            .imports(KEYVALUE_FQ)
                                            .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx, "micrometer-commons-1.11.+"))
                                            .build()
                                            .apply(getCursor(), coords.replace(), init.getArguments().get(0), init.getArguments().get(1));
                                    return JavaTemplate.builder("#{any(" + KEYVALUES_FQ + ")} = #{any(" + KEYVALUES_FQ + ")}.and(#{any(io.micrometer.common.KeyValue)})")
                                            .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx, "micrometer-commons-1.11.+"))
                                            .build()
                                            .apply(getCursor(), coords.replace(), returnIdentifier, returnIdentifier, createKeyValue);
                                }
                                if (TAGS_AND_STRING_ARRAY.matches(init) || TAGS_OF_STRING_ARRAY.matches(init)) {
                                    List<J> args = new ArrayList<>();
                                    for (int i = 0; i < init.getArguments().size(); i += 2) {
                                        args.add(JavaTemplate.builder("KeyValue.of(#{any(java.lang.String)}, #{any(java.lang.String)})")
                                                .imports(KEYVALUE_FQ)
                                                .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx, "micrometer-commons-1.11.+"))
                                                .build()
                                                .apply(getCursor(), coords.replace(), init.getArguments().get(i), init.getArguments().get(i + 1)));
                                    }
                                    return getMultiKeyValueStatement(ctx, coords, args, returnIdentifier);
                                }
                                if (TAGS_AND_TAG_ARRAY.matches(init) || TAGS_OF_TAG_ARRAY.matches(init)) {
                                    List<Expression> validArgs = ListUtils.filter(init.getArguments(), expression ->
                                            !(expression instanceof J.MethodInvocation && ((J.MethodInvocation) expression).getMethodType() != null && TypeUtils.isOfType(((J.MethodInvocation) expression).getMethodType().getDeclaringType(), JavaType.buildType(WEBMVCTAGS_FQ))));
                                    if (validArgs.isEmpty()) {
                                        return null;
                                    }
                                    List<J> args = new ArrayList<>();
                                    for (Expression arg : validArgs) {
                                        if (arg instanceof J.MethodInvocation && TAG_OF.matches(arg)) {
                                            args.add(JavaTemplate.builder("KeyValue.of(#{any(java.lang.String)}, #{any(java.lang.String)})")
                                                    .imports(KEYVALUE_FQ)
                                                    .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx, "micrometer-commons-1.11.+"))
                                                    .build()
                                                    .apply(getCursor(), coords.replace(), ((J.MethodInvocation) arg).getArguments().get(0), ((J.MethodInvocation) arg).getArguments().get(1)));
                                        } else {
                                            args.add(JavaTemplate.builder("KeyValue.of(#{any()}.getKey(), #{any()}.getValue())")
                                                    .imports(KEYVALUE_FQ)
                                                    .contextSensitive()
                                                    .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx, "micrometer-core-1.11.+", "micrometer-commons-1.11.+"))
                                                    .build()
                                                    .apply(getCursor(), coords.replace(), arg, arg));
                                        }

                                    }
                                    return getMultiKeyValueStatement(ctx, coords, args, returnIdentifier);
                                }
                                if (TAGS_AND_TAG_ITERABLE.matches(init) || TAGS_OF_TAG_ITERABLE.matches(init)) {
                                    Expression iterable = init.getArguments().get(0);
                                    String template = "for (Tag tag : #{any()}) {\n" +
                                            "    #{any(" + KEYVALUES_FQ + ")} = #{any(" + KEYVALUES_FQ + ")}.and(KeyValue.of(tag.getKey(), tag.getValue()));\n" +
                                            "}\n";
                                    J.ForEachLoop foreach = JavaTemplate.builder(template)
                                            .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx, "micrometer-core-1.11.+", "micrometer-commons-1.11.+"))
                                            .imports(TAG_FQ, KEYVALUE_FQ)
                                            .build()
                                            .apply(getCursor(), coords.replace(), iterable, returnIdentifier, returnIdentifier);
                                    return foreach.withControl(foreach.getControl().withIterable(foreach.getControl().getIterable().withPrefix(Space.SINGLE_SPACE)));
                                }
                            }
                        }
                        return original;
                    }

                    private Statement getMultiKeyValueStatement(ExecutionContext ctx, CoordinateBuilder.Statement coords, List<J> args, J.Identifier returnIdentifier) {
                        String keyValueVarArg = "#{any(io.micrometer.common.KeyValue)}";
                        String keyValueVarArgsCombined = String.join(", ", nCopies(args.size(), keyValueVarArg));
                        return JavaTemplate.builder("#{any(" + KEYVALUES_FQ + ")} = #{any(" + KEYVALUES_FQ + ")}.and(" + keyValueVarArgsCombined + ")")
                                .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx, "micrometer-commons-1.11.+"))
                                .build()
                                .apply(getCursor(), coords.replace(), ListUtils.concatAll(Arrays.asList(returnIdentifier, returnIdentifier), args).toArray());
                    }

                    @Override
                    public @Nullable J visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                        J j = super.visitMethodInvocation(method, ctx);
                        if (!(j instanceof J.MethodInvocation)) {
                            // A returned `Tags.of(..)` has become an assignment
                            return j;
                        }
                        J.MethodInvocation m = (J.MethodInvocation) j;
                        J.MethodDeclaration enclosingMethod = getCursor().firstEnclosing(J.MethodDeclaration.class);
                        if (enclosingMethod != null && "getHighCardinalityKeyValues".equals(enclosingMethod.getSimpleName())) {
                            if (m.getMethodType() != null && TypeUtils.isOfType(m.getMethodType().getDeclaringType(), JavaType.buildType(HTTPSERVLETREQUEST_FQ))) {
                                getCursor().putMessageOnFirstEnclosing(J.MethodDeclaration.class, "addHttpServletRequest", true);
                            }
                            if (m.getMethodType() != null && TypeUtils.isOfType(m.getMethodType().getDeclaringType(), JavaType.buildType(HTTPSERVLETRESPONSE_FQ))) {
                                getCursor().putMessageOnFirstEnclosing(J.MethodDeclaration.class, "addHttpServletResponse", true);
                            }
                        }

                        return m;
                    }
                });
    }
}
