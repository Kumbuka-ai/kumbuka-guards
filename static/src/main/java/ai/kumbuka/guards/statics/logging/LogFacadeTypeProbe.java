/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.logging;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.GuardedClasses;
import ai.kumbuka.guards.statics.ProbeSettings;
import ai.kumbuka.guards.statics.ServiceClasses;
import com.tngtech.archunit.core.domain.JavaClasses;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.WildcardType;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A log line takes only the platform's vocabulary (C13.2; DEC-0051).
 *
 * <p>Every parameter of every method of the two facades of C13.1 is one of the
 * types C13.2 names -- {@code VerbName}, the service's reason code,
 * {@code Status}, {@code TechnicalAddress}, {@code ScopeId}, {@code TenantId},
 * {@code Count}, {@code Elapsed}, {@code FailureReference},
 * {@code FailureCause}, and the enum of the service's start and configuration
 * problems -- never a {@code String}, a number, a uuid or any other type a
 * request could fill. And none of those types can be built from such a value:
 * each is a final class or an enum, none is a record, an enum carries no value
 * in an instance field, none has a public constructor, and none has a public
 * static method that takes a text, a number, a {@code UUID}, a
 * {@code Duration} or a container of one and returns the type -- an enum's
 * {@code valueOf} apart.
 *
 * <p>The list of types is the contract's, held here, not read off the facades:
 * a list derived from the thing it checks would agree with it whatever it said.
 * Read by reflection over the compiled facades, so that what is checked is what
 * runs.
 *
 * <h2>Settings</h2>
 *
 * <ul>
 *   <li>{@code reasonTypes}: the simple names of the service's reason code;
 *       default {@code Reason, RefusalCode}.</li>
 *   <li>{@code problemTypes}: the simple names of the enum of start and
 *       configuration problems; default {@code StartProblem}.</li>
 * </ul>
 *
 * <p>Departures are declared per method ({@code Facade.method(type)}) or per
 * type (its simple name).
 */
@ExtendWith(GuardProfileExtension.class)
public final class LogFacadeTypeProbe {

    /** The types C13.2 names beside the service's reason code and problem enum. */
    static final Set<String> PLATFORM_TYPES = Set.of("VerbName", "Status", "TechnicalAddress", "ScopeId",
        "TenantId", "Count", "Elapsed", "FailureReference", "FailureCause");

    @Test
    void every_facade_parameter_is_one_of_the_platform_s_types(GuardProfile profile) {
        ProbeSettings settings = ProbeSettings.of(profile, LogFacadeTypeProbe.class.getSimpleName(),
            "reasonTypes", "problemTypes");
        Set<String> allowed = new LinkedHashSet<>(PLATFORM_TYPES);
        allowed.addAll(settings.list("reasonTypes", List.of("Reason", "RefusalCode")));
        allowed.addAll(settings.list("problemTypes", List.of("StartProblem")));
        Findings findings = Findings.of(profile, LogFacadeTypeProbe.class, "C13.2");

        JavaClasses classes = GuardedClasses.of(profile);
        Set<Class<?>> parameterTypes = new LinkedHashSet<>();
        int methods = 0;
        for (String relative : LogFacadeAccessProbe.FACADES) {
            String name = profile.basePackage() + "." + relative;
            Optional<Class<?>> facade = ServiceClasses.find(classes, name);
            if (facade.isEmpty()) {
                findings.add(name, "is absent; C13.1 has every service log through it");
                continue;
            }
            for (Method method : facade.get().getDeclaredMethods()) {
                if (method.isSynthetic()) {
                    continue;
                }
                methods++;
                for (Class<?> parameter : method.getParameterTypes()) {
                    parameterTypes.add(parameter);
                    if (!allowed.contains(parameter.getSimpleName())) {
                        findings.add(facade.get().getSimpleName() + "." + method.getName() + "("
                            + parameter.getName() + ")", "takes a type a request could fill");
                    }
                }
            }
        }
        if (methods == 0 && findings.targets().isEmpty()) {
            throw new AssertionError(LogFacadeTypeProbe.class.getSimpleName() + " against " + profile.service()
                + ": the facades declare no method, so there is no parameter to judge");
        }
        for (Class<?> type : parameterTypes) {
            if (allowed.contains(type.getSimpleName())) {
                openings(type).forEach(opening -> findings.add(type.getSimpleName(), opening));
            }
        }
        findings.assertNone("every parameter of a log facade is one of the platform's types, and none of them can "
                + "be built from a value a caller chose",
            "Take one of the platform's types, built from what the service holds; make its constructor private and "
                + "give it no public factory from a text, a number, a uuid or a duration.");
    }

    /** The ways to build a parameter type from a value a caller could have chosen. */
    static List<String> openings(Class<?> type) {
        List<String> openings = new ArrayList<>();
        if (type.isRecord()) {
            openings.add("is a record, and a record's canonical constructor is public");
        }
        if (!type.isEnum() && !Modifier.isFinal(type.getModifiers())) {
            openings.add("is neither final nor an enum");
        }
        if (type.isEnum()) {
            for (Field field : type.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers()) && !field.isSynthetic()) {
                    openings.add("carries a value in " + field.getName());
                }
            }
        }
        for (Constructor<?> constructor : type.getDeclaredConstructors()) {
            if (Modifier.isPublic(constructor.getModifiers())) {
                openings.add("has a public constructor");
            }
        }
        for (Method method : type.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers()) && Modifier.isStatic(method.getModifiers())
                    && type.isAssignableFrom(method.getReturnType())
                    && !(type.isEnum() && "valueOf".equals(method.getName()))) {
                Class<?>[] parameters = method.getParameterTypes();
                Type[] declared = method.getGenericParameterTypes();
                for (int i = 0; i < parameters.length; i++) {
                    if (callerChosen(parameters[i]) || holdsCallerChosen(declared[i])) {
                        openings.add(method.getName() + "(" + declared[i].getTypeName()
                            + ") builds one from a value a caller could choose");
                    }
                }
            }
        }
        return openings;
    }

    private static boolean callerChosen(Class<?> parameter) {
        if (parameter.isArray()) {
            return callerChosen(parameter.getComponentType());
        }
        return parameter == Object.class
            || CharSequence.class.isAssignableFrom(parameter)
            || (parameter.isPrimitive() && parameter != boolean.class)
            || Number.class.isAssignableFrom(parameter)
            || parameter == Character.class
            || parameter == UUID.class
            || parameter == Duration.class;
    }

    /**
     * A container of such a value at any depth. A wildcard without a bound and a
     * type variable are not caller-chosen: a factory over {@code Collection<?>}
     * reads the size and none of the members.
     */
    private static boolean holdsCallerChosen(Type declared) {
        if (declared instanceof ParameterizedType generic) {
            return Arrays.stream(generic.getActualTypeArguments()).anyMatch(LogFacadeTypeProbe::argumentCallerChosen);
        }
        if (declared instanceof GenericArrayType array) {
            return holdsCallerChosen(array.getGenericComponentType());
        }
        return false;
    }

    private static boolean argumentCallerChosen(Type argument) {
        if (argument instanceof Class<?> type) {
            return callerChosen(type);
        }
        if (argument instanceof ParameterizedType generic) {
            return callerChosen((Class<?>) generic.getRawType()) || holdsCallerChosen(generic);
        }
        if (argument instanceof GenericArrayType array) {
            return argumentCallerChosen(array.getGenericComponentType());
        }
        if (argument instanceof WildcardType wildcard) {
            return Arrays.stream(wildcard.getUpperBounds()).filter(bound -> bound != Object.class)
                    .anyMatch(LogFacadeTypeProbe::argumentCallerChosen)
                || Arrays.stream(wildcard.getLowerBounds()).anyMatch(LogFacadeTypeProbe::argumentCallerChosen);
        }
        return false;
    }
}
