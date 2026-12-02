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
import lombok.Value;
import org.jspecify.annotations.Nullable;
import org.openrewrite.*;
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.AnnotationMatcher;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.RemoveAnnotationVisitor;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.tree.*;
import org.openrewrite.kotlin.KotlinParser;
import org.openrewrite.kotlin.KotlinTemplate;
import org.openrewrite.kotlin.marker.OmitBraces;
import org.openrewrite.kotlin.marker.SingleExpressionBlock;
import org.openrewrite.kotlin.tree.K;
import org.openrewrite.marker.Markers;
import org.openrewrite.marker.SearchResult;

import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

import static java.util.Collections.emptyList;
import static java.util.Collections.nCopies;
import static java.util.stream.Collectors.toSet;

public class WebSecurityConfigurerAdapter extends ScanningRecipe<AtomicBoolean> {

    private static final Collection<J.Modifier.Type> EXPLICIT_ACCESS_LEVELS = Arrays.asList(J.Modifier.Type.Public,
            J.Modifier.Type.Private, J.Modifier.Type.Protected);

    private static final String FQN_CONFIGURATION = "org.springframework.context.annotation.Configuration";
    private static final String FQN_WEB_SECURITY_CONFIGURER_ADAPTER = "org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter";
    private static final String FQN_SECURITY_FILTER_CHAIN = "org.springframework.security.web.SecurityFilterChain";
    private static final String FQN_OVERRIDE = "java.lang.Override";
    private static final String FQN_WEB_SECURITY_CUSTOMIZER = "org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer";
    private static final String FQN_INMEMORY_AUTH_CONFIG = "org.springframework.security.config.annotation.authentication.configurers.provisioning.InMemoryUserDetailsManagerConfigurer";
    private static final String FQN_INMEMORY_AUTH_MANAGER = "org.springframework.security.provisioning.InMemoryUserDetailsManager";
    private static final String FQN_JDBC_AUTH_CONFIG = "org.springframework.security.config.annotation.authentication.configurers.provisioning.JdbcUserDetailsManagerConfigurer";
    private static final String FQN_LDAP_AUTH_CONFIG = "org.springframework.security.config.annotation.authentication.configurers.ldap.LdapAuthenticationProviderConfigurer";
    private static final String FQN_AUTH_MANAGER_BUILDER = "org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder";
    private static final String FQN_USER = "org.springframework.security.core.userdetails.User";
    private static final String FQN_USER_DETAILS_BUILDER = "org.springframework.security.core.userdetails.User$UserBuilder";
    private static final String FQN_IN_MEMORY_USER_BUILDER = "org.springframework.security.config.annotation.authentication.configurers.provisioning.UserDetailsManagerConfigurer$UserDetailsBuilder";
    private static final String FQN_USER_DETAILS = "org.springframework.security.core.userdetails.UserDetails";
    private static final String FQN_BEAN = "org.springframework.context.annotation.Bean";

    private static final String FQN_ENABLE_OAUTH2_SSO = "org.springframework.boot.autoconfigure.security.oauth2.client.EnableOAuth2Sso";
    private static final String FQN_ENABLE_AUTHORIZATION_SERVER = "org.springframework.security.oauth2.config.annotation.web.configuration.EnableAuthorizationServer";
    private static final String LEGACY_OAUTH2_MESSAGE = "Migrate off the end-of-life spring-security-oauth2 project first: " +
            "it registers a WebSecurityConfigurerAdapter of its own, which cannot be combined with a SecurityFilterChain bean";

    private static final MethodMatcher CONFIGURE_HTTP_SECURITY_METHOD_MATCHER =
            new MethodMatcher("org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter configure(org.springframework.security.config.annotation.web.builders.HttpSecurity)", true);
    private static final MethodMatcher CONFIGURE_WEB_SECURITY_METHOD_MATCHER =
            new MethodMatcher("org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter configure(org.springframework.security.config.annotation.web.builders.WebSecurity)", true);
    private static final MethodMatcher CONFIGURE_AUTH_MANAGER_SECURITY_METHOD_MATCHER =
            new MethodMatcher("org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter configure(org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder)", true);

    private static final MethodMatcher USER_DETAILS_SERVICE_BEAN_METHOD_MATCHER =
            new MethodMatcher("org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter  userDetailsServiceBean()", true);
    private static final MethodMatcher AUTHENTICATION_MANAGER_BEAN_METHOD_MATCHER =
            new MethodMatcher("org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter  authenticationManagerBean()", true);

    private static final MethodMatcher IN_MEMORY_AUTHENTICATION =
            new MethodMatcher(FQN_AUTH_MANAGER_BUILDER + " inMemoryAuthentication()");
    private static final MethodMatcher AUTH_INMEMORY_WITH_USER =
            new MethodMatcher("org.springframework.security.config.annotation.authentication.configurers.provisioning.UserDetailsManagerConfigurer withUser(..)");

    private static final String HAS_CONFLICT = "has-conflict";

    private static final String FLATTEN_CLASSES = "flatten-classes";

    private enum AuthType {
        NONE,
        LDAP,
        JDBC,
        INMEMORY
    }

    @Getter
    final String displayName = "Spring Security 5.4 introduces the ability to configure `HttpSecurity` by creating a `SecurityFilterChain` bean";

    @Getter
    final String description = "The Spring Security `WebSecurityConfigurerAdapter` was deprecated 5.7, this recipe will transform `WebSecurityConfigurerAdapter` classes by using a component based approach. Check out the [spring-security-without-the-websecurityconfigureradapter](https://spring.io/blog/2022/02/21/spring-security-without-the-websecurityconfigureradapter) blog for more details. Repositories that still use `@EnableOAuth2Sso` or `@EnableAuthorizationServer` of the end-of-life `spring-security-oauth2` project are left unchanged and their `WebSecurityConfigurerAdapter` configuration classes are marked, as that project registers an adapter of its own that cannot be combined with a `SecurityFilterChain` bean. Kotlin configuration classes are migrated too.";

    @Override
    public AtomicBoolean getInitialValue(ExecutionContext ctx) {
        return new AtomicBoolean();
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getScanner(AtomicBoolean usesLegacyOAuth2) {
        // The end-of-life `spring-security-oauth2` project registers a `WebSecurityConfigurerAdapter` of its own for each of
        // these, and Spring Security refuses to start with both an adapter and a `SecurityFilterChain` bean.
        // `@EnableResourceServer` is not checked: `MigrateSpringSecurityOAuth` turns resource servers into a `SecurityFilterChain`
        // bean in the same Spring Security 6.5 upgrade, which would otherwise leave this adapter behind uncompilable.
        if (usesLegacyOAuth2.get()) {
            return TreeVisitor.noop();
        }
        return Preconditions.check(
                Preconditions.or(
                        new UsesType<>(FQN_ENABLE_OAUTH2_SSO, false),
                        new UsesType<>(FQN_ENABLE_AUTHORIZATION_SERVER, false)),
                new TreeVisitor<Tree, ExecutionContext>() {
                    @Override
                    public @Nullable Tree visit(@Nullable Tree tree, ExecutionContext ctx) {
                        usesLegacyOAuth2.set(true);
                        return tree;
                    }
                });
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor(AtomicBoolean usesLegacyOAuth2) {
        if (usesLegacyOAuth2.get()) {
            return Preconditions.check(new UsesType<>(FQN_WEB_SECURITY_CONFIGURER_ADAPTER, false), new JavaIsoVisitor<ExecutionContext>() {
                @Override
                public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                    J.ClassDeclaration c = super.visitClassDeclaration(classDecl, ctx);
                    return isAdapterConfigurationClass(c) ? SearchResult.found(c, LEGACY_OAUTH2_MESSAGE) : c;
                }
            });
        }
        return Preconditions.check(new UsesType<>(FQN_WEB_SECURITY_CONFIGURER_ADAPTER, false), new JavaIsoVisitor<ExecutionContext>() {

            @Override
            public J.@Nullable ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                boolean isWebSecurityConfigurerAdapterClass = isAdapterConfigurationClass(classDecl);
                boolean hasConflict = false;
                if (isWebSecurityConfigurerAdapterClass) {
                    for (Statement s : classDecl.getBody().getStatements()) {
                        if (s instanceof J.MethodDeclaration) {
                            J.MethodDeclaration method = (J.MethodDeclaration) s;
                            if (isConflictingMethod(method)) {
                                hasConflict = true;
                                break;
                            }
                        }
                    }
                    getCursor().putMessage(HAS_CONFLICT, hasConflict);
                    maybeRemoveImport(FQN_WEB_SECURITY_CONFIGURER_ADAPTER);
                }
                classDecl = super.visitClassDeclaration(classDecl, ctx);
                if (!isWebSecurityConfigurerAdapterClass) {
                    classDecl = processAnyClass(classDecl, ctx);
                } else if (!hasConflict) {
                    classDecl = processSecurityAdapterClass(classDecl);
                }
                return classDecl;
            }

            private J.@Nullable ClassDeclaration processSecurityAdapterClass(J.ClassDeclaration classDecl) {
                classDecl = isKotlin() ? removeKotlinAdapterSupertype(classDecl) : classDecl.withExtends(null);
                // Flatten configuration classes if applicable
                Cursor enclosingClassCursor = getCursor().getParent();
                while (enclosingClassCursor != null && !(enclosingClassCursor.getValue() instanceof J.ClassDeclaration)) {
                    enclosingClassCursor = enclosingClassCursor.getParent();
                }
                if (enclosingClassCursor != null && enclosingClassCursor.getValue() instanceof J.ClassDeclaration) {
                    J.ClassDeclaration enclosingClass = enclosingClassCursor.getValue();
                    if (enclosingClass.getType() != null && isMetaAnnotated(enclosingClass.getType(), FQN_CONFIGURATION, new HashSet<>()) && canMergeClassDeclarations(enclosingClass, classDecl)) {
                        // can flatten. Outer class is annotated as configuration bean
                        List<J.ClassDeclaration> classesToFlatten = enclosingClassCursor.getMessage(FLATTEN_CLASSES);
                        if (classesToFlatten == null) {
                            classesToFlatten = new ArrayList<>();
                            enclosingClassCursor.putMessage(FLATTEN_CLASSES, classesToFlatten);
                        }
                        // only applicable to former subclasses of WebSecurityConfigurerAdapter - other classes won't be flattened
                        classesToFlatten.add(classDecl);
                        maybeRemoveImport(FQN_CONFIGURATION);
                        classDecl = null; // remove class
                    }
                }
                return classDecl;
            }

            /// Kotlin holds `: WebSecurityConfigurerAdapter()` among the class's supertypes, as a constructor invocation.
            private J.ClassDeclaration removeKotlinAdapterSupertype(J.ClassDeclaration classDecl) {
                JContainer<TypeTree> supertypes = classDecl.getPadding().getImplements();
                if (supertypes == null) {
                    return classDecl;
                }
                List<JRightPadded<TypeTree>> elements = supertypes.getPadding().getElements();
                for (int i = 0; i < elements.size(); i++) {
                    TypeTree supertype = elements.get(i).getElement();
                    if (TypeUtils.isOfClassType(supertype.getType(), FQN_WEB_SECURITY_CONFIGURER_ADAPTER)) {
                        List<JRightPadded<TypeTree>> remaining = new ArrayList<>(elements);
                        remaining.remove(i);
                        if (remaining.isEmpty()) {
                            return classDecl.getPadding().withImplements(null);
                        }
                        if (i == 0 && remaining.get(0).getElement().getPrefix().isEmpty()) {
                            remaining.set(0, remaining.get(0).map(t -> t.withPrefix(Space.SINGLE_SPACE)));
                        }
                        return classDecl.getPadding().withImplements(supertypes.getPadding().withElements(remaining));
                    }
                }
                return classDecl;
            }

            private boolean isKotlin() {
                return getCursor().firstEnclosing(K.CompilationUnit.class) != null;
            }

            private boolean canMergeClassDeclarations(J.ClassDeclaration a, J.ClassDeclaration b) {
                Set<String> aVars = getAllVarNames(a);
                Set<String> bVars = getAllVarNames(b);
                for (String av : aVars) {
                    if (bVars.contains(av)) {
                        return false;
                    }
                }
                Set<String> aMethods = getAllMethodSignatures(a);
                Set<String> bMethods = getAllMethodSignatures(b);
                for (String am : aMethods) {
                    if (bMethods.contains(am)) {
                        return false;
                    }
                }
                return true;
            }

            private Set<String> getAllVarNames(J.ClassDeclaration c) {
                return c.getBody().getStatements().stream()
                        .filter(J.VariableDeclarations.class::isInstance)
                        .map(J.VariableDeclarations.class::cast)
                        .flatMap(vd -> vd.getVariables().stream())
                        .map(v -> v.getName().getSimpleName())
                        .collect(toSet());
            }

            private Set<String> getAllMethodSignatures(J.ClassDeclaration c) {
                return c.getBody().getStatements().stream()
                        .filter(J.MethodDeclaration.class::isInstance)
                        .map(J.MethodDeclaration.class::cast)
                        .map(this::simpleMethodSignature)
                        .collect(toSet());
            }

            private String simpleMethodSignature(J.MethodDeclaration method) {
                String fullSignature = MethodMatcher.methodPattern(method);
                int firstSpaceIdx = fullSignature.indexOf(' ');
                return firstSpaceIdx < 0 ? fullSignature : fullSignature.substring(firstSpaceIdx + 1);
            }

            private J.ClassDeclaration processAnyClass(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                // regular class case
                List<J.ClassDeclaration> toFlatten = getCursor().pollMessage(FLATTEN_CLASSES);
                if (toFlatten != null) {
                    // The message won't be 'null' for a configuration class
                    List<Statement> statements = new ArrayList<>(classDecl.getBody().getStatements().size() + toFlatten.size());
                    statements.addAll(classDecl.getBody().getStatements());
                    for (J.ClassDeclaration fc : toFlatten) {
                        for (Statement s : fc.getBody().getStatements()) {
                            if (s instanceof J.MethodDeclaration) {
                                J.MethodDeclaration m = (J.MethodDeclaration) s;
                                if (isAnnotatedWith(m.getLeadingAnnotations(), FQN_BEAN) && m.getMethodType() != null) {
                                    JavaType.FullyQualified beanType = TypeUtils.asFullyQualified(m.getMethodType().getReturnType());
                                    if (beanType == null) {
                                        continue;
                                    }
                                    String uniqueName = computeBeanNameFromClassName(fc.getSimpleName(), beanType.getClassName());
                                    List<J.Annotation> fcLeadingAnnotations = ListUtils.filter(fc.getLeadingAnnotations(),
                                            anno -> !TypeUtils.isOfClassType(anno.getType(), FQN_CONFIGURATION));
                                    JavaType.Method uniqueType = m.getMethodType().withName(uniqueName);
                                    s = m
                                            .withName(m.getName().withSimpleName(uniqueName).withType(uniqueType))
                                            .withMethodType(uniqueType)
                                            .withLeadingAnnotations(ListUtils.concatAll(m.getLeadingAnnotations(), fcLeadingAnnotations));
                                    s = autoFormat(s, ctx, new Cursor(getCursor(), classDecl.getBody()));
                                }
                            }
                            statements.add(s);
                        }
                    }
                    classDecl = classDecl.withBody(classDecl.getBody().withStatements(statements));
                }
                return classDecl;
            }

            private boolean isConflictingMethod(J.MethodDeclaration m) {
                String methodName = m.getSimpleName();
                JavaType.Method methodType = m.getMethodType();
                return (methodType == null && ("authenticationManagerBean".equals(methodName) || "userDetailsServiceBean".equals(methodName))) ||
                        (USER_DETAILS_SERVICE_BEAN_METHOD_MATCHER.matches(methodType) ||
                                AUTHENTICATION_MANAGER_BEAN_METHOD_MATCHER.matches(methodType) ||
                                (CONFIGURE_AUTH_MANAGER_SECURITY_METHOD_MATCHER.matches(methodType) && inConflictingAuthConfigMethod(m)));
            }

            private boolean inConflictingAuthConfigMethod(J.MethodDeclaration m) {
                return getAuthType(m) != AuthType.INMEMORY || m.getBody() == null || InMemoryUsers.from(m.getBody().getStatements()) == null;
            }

            @Override
            public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration m, ExecutionContext ctx) {
                Cursor classCursor = getCursor().dropParentUntil(it -> it instanceof J.ClassDeclaration || it == Cursor.ROOT_VALUE);
                if (!(classCursor.getValue() instanceof J.ClassDeclaration)) {
                    return m;
                }
                if (isConflictingMethod(m)) {
                    m = SearchResult.found(m, "Migrate manually based on https://spring.io/blog/2022/02/21/spring-security-without-the-websecurityconfigureradapter");
                } else if (!classCursor.getMessage(HAS_CONFLICT, true)) {
                    J.ClassDeclaration c = classCursor.getValue();
                    if (CONFIGURE_HTTP_SECURITY_METHOD_MATCHER.matches(m, c)) {
                        m = changeToBeanMethod(m, c, FQN_SECURITY_FILTER_CHAIN, "filterChain", true, ctx);
                    } else if (CONFIGURE_WEB_SECURITY_METHOD_MATCHER.matches(m, c)) {
                        m = changeToBeanMethod(m, c, FQN_WEB_SECURITY_CUSTOMIZER, "webSecurityCustomizer", false, ctx);
                    } else if (CONFIGURE_AUTH_MANAGER_SECURITY_METHOD_MATCHER.matches(m, c)) {
                        AuthType authType = getAuthType(m);
                        switch (authType) {
                            case INMEMORY:
                                m = changeToBeanMethod(m, c, FQN_INMEMORY_AUTH_MANAGER, "inMemoryAuthManager", false, ctx);
                                break;
                            case JDBC:
                                //TODO: implement
                                break;
                            case LDAP:
                                //TODO: implement
                                break;
                            default:
                                throw new IllegalStateException();
                        }
                    } else if (overridesOnlyAdapterMethod(m.getMethodType(), c)) {
                        // The method no longer has anything to override once the adapter is gone
                        m = removeOverride(m, c, ctx);
                    }
                }
                return super.visitMethodDeclaration(m, ctx);
            }

            private J.MethodDeclaration removeOverride(J.MethodDeclaration m, J.ClassDeclaration c, ExecutionContext ctx) {
                if (isKotlin()) {
                    return removeKotlinOverrideModifier(m, c);
                }
                J.MethodDeclaration withoutOverride = (J.MethodDeclaration) new RemoveAnnotationVisitor(new AnnotationMatcher("@" + FQN_OVERRIDE))
                        .visitNonNull(m, ctx, getCursor().getParentOrThrow());
                if (withoutOverride != m) {
                    maybeRemoveImport(FQN_OVERRIDE);
                }
                return withoutOverride;
            }

            /// Kotlin members are final unless they override something, so a method of an `open` class (one written
            /// for a build without the `kotlin-spring` compiler plugin) is made `open` in place of `override`, as
            /// Spring proxies `@Configuration` classes and their `@Bean` methods.
            private J.MethodDeclaration removeKotlinOverrideModifier(J.MethodDeclaration m, J.ClassDeclaration c) {
                boolean openClass = false;
                for (J.Modifier mod : c.getModifiers()) {
                    if ("open".equals(mod.getKeyword()) || mod.getType() == J.Modifier.Type.Abstract) {
                        openClass = true;
                        break;
                    }
                }
                List<J.Modifier> modifiers = new ArrayList<>(m.getModifiers());
                for (int i = 0; i < modifiers.size(); i++) {
                    J.Modifier modifier = modifiers.get(i);
                    if (modifier.getType() == J.Modifier.Type.LanguageExtension && "override".equals(modifier.getKeyword())) {
                        if (openClass) {
                            modifiers.set(i, modifier.withKeyword("open"));
                        } else {
                            modifiers.remove(i);
                            for (int j = i; j < modifiers.size(); j++) {
                                if (modifiers.get(j).getKeyword() != null) {
                                    modifiers.set(j, modifiers.get(j).withPrefix(modifier.getPrefix()));
                                    break;
                                }
                            }
                        }
                        return m.withModifiers(modifiers);
                    }
                }
                return m;
            }

            private J.MethodDeclaration changeToBeanMethod(J.MethodDeclaration m, J.ClassDeclaration c, String fqnReturnType, String newMethodName, boolean keepParams, ExecutionContext ctx) {
                JavaType.FullyQualified inmemoryAuthConfigType = (JavaType.FullyQualified) JavaType.buildType(fqnReturnType);
                JavaType.Method type = m.getMethodType();
                if (type != null) {
                    type = type.withName(newMethodName).withReturnType(inmemoryAuthConfigType);
                    if (!keepParams) {
                        for (JavaType pt : type.getParameterTypes()) {
                            maybeRemoveImport(TypeUtils.asFullyQualified(pt));
                        }
                        type = type.withParameterTypes(emptyList()).withParameterNames(emptyList());
                    }
                }
                Space returnPrefix = m.getReturnTypeExpression() == null ? Space.EMPTY : m.getReturnTypeExpression().getPrefix();
                m = m.withLeadingAnnotations(ListUtils.map(m.getLeadingAnnotations(), anno -> {
                            if (TypeUtils.isOfClassType(anno.getType(), FQN_OVERRIDE)) {
                                maybeRemoveImport(FQN_OVERRIDE);
                                return null;
                            }
                            return anno;
                        }))
                        .withReturnTypeExpression(new J.Identifier(Tree.randomId(), returnPrefix, Markers.EMPTY, emptyList(), inmemoryAuthConfigType.getClassName(), inmemoryAuthConfigType, null))
                        .withName(m.getName().withSimpleName(newMethodName).withType(type))
                        .withMethodType(type)
                        .withModifiers(ListUtils.filter(m.getModifiers(), modifier -> !EXPLICIT_ACCESS_LEVELS.contains(modifier.getType())));
                if (isKotlin()) {
                    m = removeKotlinOverrideModifier(m, c);
                    // Overrides generated from the Java signature often declare `HttpSecurity?`, which `http.build()` can't
                    // be called on. Spring never injects `null` into a `@Bean` method, so the parameter is made non-null.
                    m = m.withParameters(ListUtils.map(m.getParameters(), param -> {
                        if (param instanceof J.VariableDeclarations && ((J.VariableDeclarations) param).getTypeExpression() instanceof J.NullableType) {
                            J.VariableDeclarations vd = (J.VariableDeclarations) param;
                            J.NullableType nullable = (J.NullableType) vd.getTypeExpression();
                            return vd.withTypeExpression(nullable.getTypeTree().withPrefix(nullable.getPrefix()));
                        }
                        return param;
                    }));
                }

                if (!keepParams) {
                    m = m.withParameters(emptyList());
                }

                maybeAddImport(inmemoryAuthConfigType);
                maybeAddImport(FQN_BEAN);
                return JavaTemplate.builder("@Bean")
                        .imports(FQN_BEAN)
                        .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx, "spring-context-6"))
                        .build()
                        // not calling `updateCursor()` here because `visitBlock()` currently requires the original to be stored in the cursor
                        .apply(new Cursor(getCursor().getParentOrThrow(), m),
                                m.getCoordinates().addAnnotation(Comparator.comparing(J.Annotation::getSimpleName)));
            }

            @Override
            public J.Block visitBlock(J.Block block, ExecutionContext ctx) {
                J.Block b = super.visitBlock(block, ctx);
                updateCursor(b);
                if (getCursor().getParent() != null && getCursor().getParent().getValue() instanceof J.MethodDeclaration) {
                    J.MethodDeclaration parentMethod = getCursor().getParent().getValue();
                    Cursor classDeclCursor = getCursor().dropParentUntil(it -> it instanceof J.ClassDeclaration || it == Cursor.ROOT_VALUE);
                    if (!(classDeclCursor.getValue() instanceof J.ClassDeclaration)) {
                        return b;
                    }
                    J.ClassDeclaration classDecl = classDeclCursor.getValue();
                    if (!classDeclCursor.getMessage(HAS_CONFLICT, true)) {
                        if (isKotlin() && isConvertedMethod(parentMethod, classDecl)) {
                            b = toBlockBody(b, parentMethod, classDecl);
                            updateCursor(b);
                        }
                        if (CONFIGURE_HTTP_SECURITY_METHOD_MATCHER.matches(parentMethod, classDecl)) {
                            b = isKotlin() ? handleKotlinHttpSecurity(b, parentMethod, ctx) : handleHttpSecurity(b, parentMethod, ctx);
                        } else if (CONFIGURE_WEB_SECURITY_METHOD_MATCHER.matches(parentMethod, classDecl)) {
                            b = isKotlin() ? handleKotlinWebSecurity(b, parentMethod, ctx) : handleWebSecurity(b, parentMethod);
                        } else if (CONFIGURE_AUTH_MANAGER_SECURITY_METHOD_MATCHER.matches(parentMethod, classDecl)) {
                            AuthType authType = getAuthType(parentMethod);
                            switch (authType) {
                                case INMEMORY:
                                    b = handleAuthInMemory(b, ctx);
                                    break;
                                case LDAP:
                                    //TODO: implement
                                    break;
                                case JDBC:
                                    //TODO: implement
                                    break;
                            }
                        }
                    }
                }
                return b;
            }

            private boolean isConvertedMethod(J.MethodDeclaration m, J.ClassDeclaration c) {
                return CONFIGURE_HTTP_SECURITY_METHOD_MATCHER.matches(m, c) ||
                       CONFIGURE_WEB_SECURITY_METHOD_MATCHER.matches(m, c) ||
                       CONFIGURE_AUTH_MANAGER_SECURITY_METHOD_MATCHER.matches(m, c) && getAuthType(m) == AuthType.INMEMORY;
            }

            /// Turns a Kotlin expression body, `fun configure(http: HttpSecurity) = http.x()`, into a block body.
            private J.Block toBlockBody(J.Block b, J.MethodDeclaration method, J.ClassDeclaration c) {
                if (!b.getMarkers().findFirst(SingleExpressionBlock.class).isPresent() || b.getStatements().size() != 1) {
                    return b;
                }
                Statement statement = b.getStatements().get(0);
                J expression = statement instanceof K.Return ? ((K.Return) statement).getExpression().getExpression() :
                        statement instanceof J.Return ? ((J.Return) statement).getExpression() : statement;
                if (!(expression instanceof Statement)) {
                    return b;
                }
                String indent = indentOf(method.getPrefix());
                String step = indent.length() > indentOf(c.getPrefix()).length() ? indent.substring(indentOf(c.getPrefix()).length()) : "    ";
                return b.withMarkers(b.getMarkers().removeByType(SingleExpressionBlock.class).removeByType(OmitBraces.class)
                                .removeByType(org.openrewrite.java.marker.OmitBraces.class))
                        .withStatements(Collections.singletonList(((Statement) expression).withPrefix(Space.format("\n" + indent + step))))
                        .withEnd(Space.format("\n" + indent));
            }

            private String indentOf(Space prefix) {
                String whitespace = prefix.getLastWhitespace();
                return whitespace.substring(whitespace.lastIndexOf('\n') + 1);
            }

            private Space statementPrefix(J.Block b, J.MethodDeclaration method) {
                if (!b.getStatements().isEmpty()) {
                    return Space.format(b.getStatements().get(b.getStatements().size() - 1).getPrefix().getWhitespace());
                }
                return Space.format("\n" + indentOf(method.getPrefix()) + "    ");
            }

            private J.Block handleKotlinHttpSecurity(J.Block b, J.MethodDeclaration parentMethod, ExecutionContext ctx) {
                J.Identifier http = ((J.VariableDeclarations) parentMethod.getParameters().get(0)).getVariables().get(0).getName();
                List<Statement> statements = b.getStatements();
                for (int i = 0; i < statements.size(); i++) {
                    Statement stmt = statements.get(i);
                    if (stmt instanceof J.MethodInvocation && CONFIGURE_HTTP_SECURITY_METHOD_MATCHER.matches(((J.MethodInvocation) stmt).getMethodType())) {
                        // Inline the defaults that `WebSecurityConfigurerAdapter#configure(HttpSecurity)` applied
                        Expression arg = ((J.MethodInvocation) stmt).getArguments().get(0);
                        List<Statement> defaults = new ArrayList<>();
                        for (String call : Arrays.asList(".authorizeRequests { requests -> requests.anyRequest().authenticated() }", ".formLogin()", ".httpBasic()")) {
                            J.Block replaced = KotlinTemplate.builder("#{any(org.springframework.security.config.annotation.web.builders.HttpSecurity)}" + call)
                                    .parser(KotlinParser.builder().classpathFromResources(ctx, "spring-security-config-5.8", "spring-security-web-5.8"))
                                    .build()
                                    .apply(updateCursor(b), stmt.getCoordinates().replace(), arg);
                            defaults.add(replaced.getStatements().get(i).withPrefix(stmt.getPrefix()));
                        }
                        List<Statement> inlined = new ArrayList<>(statements.subList(0, i));
                        inlined.addAll(defaults);
                        inlined.addAll(statements.subList(i + 1, statements.size()));
                        b = b.withStatements(inlined);
                        break;
                    }
                }
                Space prefix = statementPrefix(b, parentMethod);
                b = KotlinTemplate.builder("return #{any(org.springframework.security.config.annotation.web.builders.HttpSecurity)}.build()")
                        .parser(KotlinParser.builder().classpathFromResources(ctx, "spring-security-config-5.8", "spring-security-web-5.8"))
                        .build()
                        .apply(updateCursor(b), b.getCoordinates().lastStatement(), http);
                return b.withStatements(ListUtils.mapLast(b.getStatements(), last -> last.withPrefix(prefix)));
            }

            private J.Block handleKotlinWebSecurity(J.Block b, J.MethodDeclaration parentMethod, ExecutionContext ctx) {
                String web = ((J.VariableDeclarations) parentMethod.getParameters().get(0)).getVariables().get(0).getName().getSimpleName();
                List<Statement> statements = b.getStatements();
                Space prefix = statementPrefix(b, parentMethod);
                String step = prefix.getIndent().length() > b.getEnd().getIndent().length() ?
                        prefix.getIndent().substring(b.getEnd().getIndent().length()) : "    ";
                maybeAddImport(FQN_WEB_SECURITY_CUSTOMIZER);
                b = KotlinTemplate.builder("return WebSecurityCustomizer { " + web + " -> }")
                        .imports(FQN_WEB_SECURITY_CUSTOMIZER)
                        .parser(KotlinParser.builder().classpathFromResources(ctx, "spring-security-config-5.8", "spring-security-web-5.8"))
                        .build()
                        .apply(updateCursor(b.withStatements(emptyList())), b.withStatements(emptyList()).getCoordinates().lastStatement());
                Statement returnStatement = b.getStatements().get(0);
                J.Return returnCustomizer = returnStatement instanceof K.Return ? ((K.Return) returnStatement).getExpression() : (J.Return) returnStatement;
                J.Return customizer = returnCustomizer
                        .withExpression((Expression) new JavaIsoVisitor<Integer>() {
                            @Override
                            public J.Lambda visitLambda(J.Lambda lambda, Integer p) {
                                if (!(lambda.getBody() instanceof J.Block)) {
                                    return lambda;
                                }
                                J.Block body = (J.Block) lambda.getBody();
                                return lambda.withBody(body
                                        .withStatements(ListUtils.map(statements, st -> shiftRight(st, step)))
                                        .withEnd(Space.format(prefix.getWhitespace())));
                            }
                        }.visitNonNull(returnCustomizer.getExpression(), 0));
                return b.withStatements(Collections.singletonList(returnStatement instanceof K.Return ?
                        ((K.Return) returnStatement).withExpression(customizer).withPrefix(prefix) : customizer.withPrefix(prefix)));
            }

            /// Indents every line of the tree by one more step.
            private <T extends J> T shiftRight(T tree, String step) {
                //noinspection unchecked
                return (T) new JavaIsoVisitor<Integer>() {
                    @Override
                    public Space visitSpace(@Nullable Space space, Space.Location loc, Integer p) {
                        if (space == null) {
                            return Space.EMPTY;
                        }
                        Space s = space.getWhitespace().contains("\n") ? space.withWhitespace(space.getWhitespace().replace("\n", "\n" + step)) : space;
                        return s.withComments(ListUtils.map(s.getComments(), c -> c.getSuffix().contains("\n") ? c.withSuffix(c.getSuffix().replace("\n", "\n" + step)) : c));
                    }
                }.visitNonNull(tree, 0);
            }

            private J.Block handleHttpSecurity(J.Block b, J.MethodDeclaration parentMethod, ExecutionContext ctx) {
                for (Statement stmt : b.getStatements()) {
                    if (stmt instanceof J.MethodInvocation && CONFIGURE_HTTP_SECURITY_METHOD_MATCHER.matches(((J.MethodInvocation) stmt).getMethodType())) {
                        // Inline the defaults that `WebSecurityConfigurerAdapter#configure(HttpSecurity)` applied
                        b = JavaTemplate.builder("#{http:any(org.springframework.security.config.annotation.web.builders.HttpSecurity)}.authorizeRequests((requests) -> requests.anyRequest().authenticated());\n" +
                                                 "#{http}.formLogin();\n" +
                                                 "#{http}.httpBasic();")
                                .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx, "spring-security-config-5.8", "spring-security-web-5.8"))
                                .build()
                                .apply(updateCursor(b), stmt.getCoordinates().replace(), ((J.MethodInvocation) stmt).getArguments().get(0));
                        break;
                    }
                }
                return JavaTemplate.builder("return #{any(org.springframework.security.config.annotation.SecurityBuilder)}.build();")
                        .contextSensitive()
                        .javaParser(JavaParser.fromJavaVersion()
                                .dependsOn("package org.springframework.security.config.annotation;" +
                                        "public interface SecurityBuilder<O> {\n" +
                                        "    O build() throws Exception;" +
                                        "}"))
                        .imports("org.springframework.security.config.annotation.SecurityBuilder")
                        .build()
                        .apply(
                                updateCursor(b),
                                b.getCoordinates().lastStatement(),
                                ((J.VariableDeclarations) parentMethod.getParameters().get(0)).getVariables().get(0).getName()
                        );
            }

            private J.Block handleWebSecurity(J.Block b, J.MethodDeclaration parentMethod) {
                String t = "return (" + ((J.VariableDeclarations) parentMethod.getParameters().get(0)).getVariables().get(0).getName().getSimpleName() + ") -> #{any()};";
                b = JavaTemplate.builder(t)
                        .contextSensitive()
                        .javaParser(JavaParser.fromJavaVersion())
                        .build()
                        .apply(
                                getCursor(),
                                b.getCoordinates().firstStatement(), b
                        );
                return b.withStatements(ListUtils.map(b.getStatements(), (index, stmt) -> {
                    if (index == 0) {
                        return stmt;
                    }
                    return null;
                }));
            }

            private J.Block handleAuthInMemory(J.Block b, ExecutionContext ctx) {
                InMemoryUsers users = InMemoryUsers.from(b.getStatements());
                if (users == null) {
                    return b;
                }
                maybeAddImport(FQN_USER);
                JavaTemplate template = isKotlin() ?
                        KotlinTemplate.builder("return InMemoryUserDetailsManager(" + users.getTemplate() + ")")
                                .parser(KotlinParser.builder().classpathFromResources(ctx, "spring-security-core-6"))
                                .imports(FQN_INMEMORY_AUTH_MANAGER, FQN_USER)
                                .build() :
                        JavaTemplate.builder("return new InMemoryUserDetailsManager(" + users.getTemplate() + ");")
                        .contextSensitive()
                        .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx, "spring-security-core-6"))
                        .imports(FQN_INMEMORY_AUTH_MANAGER, FQN_USER)
                        .build();
                b = b.withStatements(ListUtils.mapLast(b.getStatements(), last -> null));
                b = template.apply(updateCursor(b), b.getCoordinates().lastStatement(), users.getParameters());
                Cursor blockCursor = updateCursor(b);
                b = b.withStatements(ListUtils.mapLast(b.getStatements(), returnStatement -> autoFormat(returnStatement, ctx, blockCursor)));
                maybeRemoveImport(FQN_AUTH_MANAGER_BUILDER);
                maybeAddImport(FQN_INMEMORY_AUTH_MANAGER);
                return b;
            }
        });
    }

    private static String computeBeanNameFromClassName(String className, String beanType) {
        String lowerCased = Character.toLowerCase(className.charAt(0)) + className.substring(1);
        String newName = lowerCased
                .replace("WebSecurityConfigurerAdapter", beanType)
                .replace("SecurityConfigurerAdapter", beanType)
                .replace("ConfigurerAdapter", beanType)
                .replace("Adapter", beanType);
        if (lowerCased.equals(newName)) {
            newName = newName + beanType;
        }
        return newName;
    }

    /// Whether the method overrides one the adapter declares or inherits, and nothing else the class still extends.
    private static boolean overridesOnlyAdapterMethod(JavaType.@Nullable Method method, J.ClassDeclaration c) {
        if (method == null || c.getType() == null || method.hasFlags(Flag.Static)) {
            return false;
        }
        JavaType.FullyQualified adapter = null;
        List<JavaType.FullyQualified> others = new ArrayList<>();
        for (JavaType.FullyQualified supertype : supertypesOf(c.getType())) {
            if (TypeUtils.isOfClassType(supertype, FQN_WEB_SECURITY_CONFIGURER_ADAPTER)) {
                adapter = supertype;
            } else {
                others.add(supertype);
            }
        }
        if (adapter == null || !declares(adapter, method, new HashSet<>())) {
            return false;
        }
        for (JavaType.FullyQualified other : others) {
            if (declares(other, method, new HashSet<>())) {
                return false;
            }
        }
        return true;
    }

    private static List<JavaType.FullyQualified> supertypesOf(JavaType.FullyQualified type) {
        List<JavaType.FullyQualified> supertypes = new ArrayList<>();
        if (type.getSupertype() != null) {
            supertypes.add(type.getSupertype());
        }
        supertypes.addAll(type.getInterfaces());
        return supertypes;
    }

    private static boolean declares(JavaType.FullyQualified type, JavaType.Method method, Set<String> visited) {
        // Methods of `Object` are still overridden once the adapter is gone
        if (!visited.add(type.getFullyQualifiedName()) || "java.lang.Object".equals(type.getFullyQualifiedName())) {
            return false;
        }
        for (JavaType.Method m : type.getMethods()) {
            if (m.getName().equals(method.getName()) && !m.hasFlags(Flag.Private) && !m.hasFlags(Flag.Static) &&
                m.getParameterTypes().size() == method.getParameterTypes().size()) {
                boolean same = true;
                for (int i = 0; i < m.getParameterTypes().size(); i++) {
                    if (!TypeUtils.isOfType(TypeUtils.asFullyQualified(m.getParameterTypes().get(i)), TypeUtils.asFullyQualified(method.getParameterTypes().get(i))) &&
                        !TypeUtils.isOfType(m.getParameterTypes().get(i), method.getParameterTypes().get(i))) {
                        same = false;
                        break;
                    }
                }
                if (same) {
                    return true;
                }
            }
        }
        for (JavaType.FullyQualified supertype : supertypesOf(type)) {
            if (declares(supertype, method, visited)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isAdapterConfigurationClass(J.ClassDeclaration classDecl) {
        return TypeUtils.isAssignableTo(FQN_WEB_SECURITY_CONFIGURER_ADAPTER, classDecl.getType()) &&
                (isAnnotatedWith(classDecl.getLeadingAnnotations(), FQN_CONFIGURATION) ||
                 classDecl.getType() != null && isMetaAnnotated(classDecl.getType(), FQN_CONFIGURATION, new HashSet<>()));
    }

    private static boolean isMetaAnnotated(JavaType.FullyQualified t, String fqn, Set<JavaType.FullyQualified> visited) {
        for (JavaType.FullyQualified a : t.getAnnotations()) {
            if (!visited.contains(a)) {
                visited.add(a);
                if (fqn.equals(a.getFullyQualifiedName())) {
                    return true;
                }
                boolean metaAnnotated = isMetaAnnotated(a, fqn, visited);
                if (metaAnnotated) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isAnnotatedWith(Collection<J.Annotation> annotations, String annotationType) {
        return annotations.stream().anyMatch(a -> TypeUtils.isOfClassType(a.getType(), annotationType));
    }

    private static AuthType getAuthType(J.MethodDeclaration m) {
        if (m.getBody() == null || m.getBody().getStatements().isEmpty()) {
            return AuthType.NONE;
        }
        Statement lastStatement = m.getBody().getStatements().get(m.getBody().getStatements().size() - 1);
        if (lastStatement instanceof J.MethodInvocation) {
            for (J.MethodInvocation invocation = (J.MethodInvocation) lastStatement; invocation != null; ) {
                Expression target = invocation.getSelect();
                if (target != null) {
                    JavaType.FullyQualified type = TypeUtils.asFullyQualified(target.getType());
                    if (type != null) {
                        switch (type.getFullyQualifiedName()) {
                            case FQN_INMEMORY_AUTH_CONFIG:
                                return AuthType.INMEMORY;
                            case FQN_LDAP_AUTH_CONFIG:
                                return AuthType.LDAP;
                            case FQN_JDBC_AUTH_CONFIG:
                                return AuthType.JDBC;
                        }
                    }
                    if (target instanceof J.MethodInvocation) {
                        invocation = (J.MethodInvocation) target;
                        continue;
                    }
                }
                invocation = null;
            }

        }
        return AuthType.NONE;
    }

    /// The users of an `auth.inMemoryAuthentication().withUser(..)` chain as `InMemoryUserDetailsManager` constructor arguments.
    @Value
    private static class InMemoryUsers {
        String template;
        Object[] parameters;

        /// @return `null` when the last statement configures more than in-memory users, or the `AuthenticationManagerBuilder`
        /// is used elsewhere, as either would be lost in the conversion.
        static @Nullable InMemoryUsers from(List<Statement> statements) {
            if (statements.isEmpty() || !(statements.get(statements.size() - 1) instanceof J.MethodInvocation)) {
                return null;
            }
            List<J.MethodInvocation> chain = new ArrayList<>();
            Expression select = (Expression) statements.get(statements.size() - 1);
            while (select instanceof J.MethodInvocation) {
                chain.add(0, (J.MethodInvocation) select);
                select = ((J.MethodInvocation) select).getSelect();
            }
            if (!(select instanceof J.Identifier) || !IN_MEMORY_AUTHENTICATION.matches(chain.get(0)) ||
                    isReferenced((J.Identifier) select, statements.subList(0, statements.size() - 1))) {
                return null;
            }

            List<String> users = new ArrayList<>();
            List<Object> parameters = new ArrayList<>();
            @Nullable StringBuilder userBuilder = null;
            for (J.MethodInvocation call : chain.subList(1, chain.size())) {
                if (AUTH_INMEMORY_WITH_USER.matches(call) && call.getMethodType() != null) {
                    if (userBuilder != null) {
                        users.add(userBuilder.append(".build()").toString());
                        userBuilder = null;
                    }
                    JavaType parameterType = call.getMethodType().getParameterTypes().get(0);
                    parameters.add(call.getArguments().get(0));
                    if (TypeUtils.isString(parameterType)) {
                        userBuilder = new StringBuilder("User.withUsername(#{any(java.lang.String)})");
                    } else if (TypeUtils.isOfClassType(parameterType, FQN_USER_DETAILS_BUILDER)) {
                        users.add("#{any()}.build()");
                    } else if (TypeUtils.isOfClassType(parameterType, FQN_USER_DETAILS)) {
                        users.add("#{any()}");
                    } else {
                        return null;
                    }
                } else if (userBuilder != null && call.getMethodType() != null &&
                        TypeUtils.isOfClassType(call.getMethodType().getDeclaringType(), FQN_IN_MEMORY_USER_BUILDER)) {
                    if ("and".equals(call.getSimpleName())) {
                        users.add(userBuilder.append(".build()").toString());
                        userBuilder = null;
                    } else {
                        List<Expression> args = ListUtils.filter(call.getArguments(), arg -> !(arg instanceof J.Empty));
                        userBuilder.append('.').append(call.getSimpleName()).append('(')
                                .append(String.join(", ", nCopies(args.size(), "#{any()}"))).append(')');
                        parameters.addAll(args);
                    }
                } else {
                    return null;
                }
            }
            if (userBuilder != null) {
                users.add(userBuilder.append(".build()").toString());
            }
            if (users.isEmpty()) {
                return null;
            }
            String template = users.size() == 1 ? users.get(0) : "\n" + String.join(",\n", users);
            return new InMemoryUsers(template, parameters.toArray());
        }

        private static boolean isReferenced(J.Identifier identifier, List<Statement> statements) {
            JavaIsoVisitor<AtomicBoolean> visitor = new JavaIsoVisitor<AtomicBoolean>() {
                @Override
                public J.Identifier visitIdentifier(J.Identifier id, AtomicBoolean found) {
                    if (id.getSimpleName().equals(identifier.getSimpleName())) {
                        found.set(true);
                    }
                    return id;
                }
            };
            return statements.stream().anyMatch(statement -> visitor.reduce(statement, new AtomicBoolean()).get());
        }
    }
}
