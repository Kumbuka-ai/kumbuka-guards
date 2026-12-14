/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.texts;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A placeholder of a text takes only the platform's vocabulary, built only from
 * the declaration (C12.3; DEC-0043 R18).
 *
 * <p>By reflection over every message bundle: each method renders a
 * {@code String}, and each of its parameters is one of {@code ArgumentName},
 * {@code ArgumentPath}, {@code VerbName}, {@code ReasonCode} and {@code Bound}
 * of the service's {@code surface} package, or a {@code List} of one of them --
 * never a {@code String}, which could carry anything a caller sent. And each
 * of those types is built only from the declaration: none has a public
 * constructor, and no public static method builds one from a
 * {@code String}, a {@code CharSequence} or an {@code Object}; an enum's own
 * {@code valueOf} yields a declared constant or nothing and is admitted.
 *
 * <p>The types are named here, as the contract names them, and not read off
 * the bundles. The bundles must have at least one placeholder between them, or
 * there is nothing to judge.
 *
 * <p><strong>Conditional</strong> for the closed module of an edition (the
 * profile {@code edition}): it runs where the module carries a
 * {@code @MessageBundle} under its base package, and is aborted with the reason
 * where it carries none, since such a module addresses no text of its own to a
 * caller. The condition is read off the code; no setting turns it. Against a
 * service and the router it always runs.
 *
 * <p>Departures are declared per method ({@code Bundle.method}) or per type
 * (its simple name).
 */
@ExtendWith(GuardProfileExtension.class)
public final class MessagePlaceholderTypeProbe {

    /** The placeholder types of C12.3, in the service's surface package. */
    public static final List<String> PLACEHOLDERS = List.of("ArgumentName", "ArgumentPath", "VerbName",
        "ReasonCode", "Bound");

    @Test
    void every_placeholder_takes_the_platform_s_vocabulary(GuardProfile profile) {
        MessageBundles.assumeBundlesUnderEdition(profile, MessagePlaceholderTypeProbe.class, "C12.3");
        Set<String> admitted = new LinkedHashSet<>();
        PLACEHOLDERS.forEach(type -> admitted.add(profile.basePackage() + ".surface." + type));
        Findings findings = Findings.of(profile, MessagePlaceholderTypeProbe.class, "C12.3");
        Set<Class<?>> used = new LinkedHashSet<>();
        int placeholders = 0;
        for (Class<?> bundle : MessageBundles.of(profile)) {
            for (Method method : MessageBundles.methods(bundle)) {
                String target = bundle.getSimpleName() + "." + method.getName();
                if (method.getReturnType() != String.class) {
                    findings.add(target, "renders " + method.getReturnType().getSimpleName() + ", not a String");
                }
                for (Type parameter : method.getGenericParameterTypes()) {
                    placeholders++;
                    Class<?> element = placeholderClass(parameter);
                    if (element == null || !admitted.contains(element.getName())) {
                        findings.add(target, "takes " + parameter.getTypeName() + ", which is none of the "
                            + "placeholder types of C12.3 in " + profile.basePackage() + ".surface");
                    } else {
                        used.add(element);
                    }
                }
            }
        }
        if (placeholders == 0) {
            throw new AssertionError(MessagePlaceholderTypeProbe.class.getSimpleName() + " against "
                + profile.service() + ": the bundles take no placeholder, so there is nothing to judge");
        }
        for (Class<?> type : used) {
            mintable(type).forEach(way -> findings.add(type.getSimpleName(), way));
        }
        findings.assertNone("every placeholder takes ArgumentName, ArgumentPath, VerbName, ReasonCode or Bound, or "
                + "a List of one of them, and each is built from the declaration alone",
            "Take the type the declaration builds; make its constructor private and give it no public factory "
                + "from a text, so a name that arrived undeclared cannot become one.");
    }

    /** The class a placeholder carries: the type itself, or a list's element; null for anything else. */
    static Class<?> placeholderClass(Type type) {
        if (type instanceof Class<?> plain) {
            return plain;
        }
        if (type instanceof ParameterizedType generic && generic.getRawType() == List.class
                && generic.getActualTypeArguments()[0] instanceof Class<?> element) {
            return element;
        }
        return null;
    }

    /** The public ways from a text to a placeholder type. */
    static List<String> mintable(Class<?> type) {
        List<String> ways = new ArrayList<>();
        for (Constructor<?> constructor : type.getDeclaredConstructors()) {
            if (Modifier.isPublic(constructor.getModifiers())) {
                ways.add("has a public constructor (" + String.join(", ", Arrays.stream(constructor.getParameterTypes())
                    .map(Class::getSimpleName).toList()) + ")");
            }
        }
        for (Method method : type.getDeclaredMethods()) {
            boolean factory = Modifier.isStatic(method.getModifiers()) && Modifier.isPublic(method.getModifiers())
                && type.isAssignableFrom(method.getReturnType());
            boolean enumValueOf = type.isEnum() && method.getName().equals("valueOf");
            boolean fromText = Arrays.stream(method.getParameterTypes())
                .anyMatch(p -> p == String.class || p == CharSequence.class || p == Object.class);
            if (factory && fromText && !enumValueOf) {
                ways.add(method.getName() + " builds one from a text");
            }
        }
        return ways;
    }
}
