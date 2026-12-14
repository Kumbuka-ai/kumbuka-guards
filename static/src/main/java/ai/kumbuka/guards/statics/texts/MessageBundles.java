/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.texts;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.ProfileKind;
import ai.kumbuka.guards.statics.GuardedClasses;
import ai.kumbuka.guards.statics.ServiceClasses;
import org.junit.jupiter.api.Assumptions;

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * The Qute type-safe message bundles of a service, read by reflection.
 *
 * <p>The annotations are found by their names, {@code io.quarkus.qute.i18n.*},
 * so the kit does not depend on Qute: the service has it on its class path, and
 * that is where the probes run.
 */
public final class MessageBundles {

    static final String MESSAGE_BUNDLE = "io.quarkus.qute.i18n.MessageBundle";
    static final String MESSAGE = "io.quarkus.qute.i18n.Message";
    static final String LOCALIZED = "io.quarkus.qute.i18n.Localized";

    private MessageBundles() {
    }

    /** Every production class under the base package annotated as a message bundle. */
    public static List<Class<?>> of(GuardProfile profile) {
        return GuardedClasses.of(profile).stream()
            .filter(type -> type.isAnnotatedWith(MESSAGE_BUNDLE))
            .map(ServiceClasses::load)
            .sorted((a, b) -> a.getName().compareTo(b.getName()))
            .toList();
    }

    /**
     * Aborts {@code probe} against the closed module of an edition that carries
     * no message bundle under its base package. Such a module addresses no text
     * of its own to a caller, so a rule over the texts of the bundles has no
     * subject there. The condition is read off the code, not off a setting: a
     * closed module that carries a bundle is held to the rule in full, and
     * against a service or the router nothing is aborted.
     */
    public static void assumeBundlesUnderEdition(GuardProfile profile, Class<?> probe, String rule) {
        if (profile.profile() == ProfileKind.EDITION && of(profile).isEmpty()) {
            Assumptions.abort(probe.getSimpleName() + " not run against " + profile.service() + ": the closed module "
                + "carries no @MessageBundle under " + profile.basePackage() + ", so it addresses no text of its own "
                + "to a caller and " + rule + " has no subject there; a closed module that carries a bundle is held "
                + "to it in full");
        }
    }

    /** The methods of a bundle that render a text: declared, neither synthetic nor default. */
    public static List<Method> methods(Class<?> bundle) {
        return Arrays.stream(bundle.getDeclaredMethods())
            .filter(method -> !method.isSynthetic() && !method.isDefault()
                && !Modifier.isStatic(method.getModifiers()))
            .sorted((a, b) -> a.getName().compareTo(b.getName()))
            .toList();
    }

    /** The name of the bundle, which names its file: the {@code value} of {@code @MessageBundle}. */
    public static String name(Class<?> bundle) {
        return annotation(bundle, MESSAGE_BUNDLE).map(a -> element(a, "value")).orElseThrow();
    }

    /** The annotation named {@code type} on {@code element}, where it carries one. */
    static Optional<Annotation> annotation(AnnotatedElement element, String type) {
        return Arrays.stream(element.getAnnotations())
            .filter(a -> a.annotationType().getName().equals(type))
            .findFirst();
    }

    /** The value of the element {@code name} of an annotation. */
    static String element(Annotation annotation, String name) {
        try {
            return String.valueOf(annotation.annotationType().getMethod(name).invoke(annotation));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("@" + annotation.annotationType().getName() + " has no element " + name, e);
        }
    }

    /** Whether the element {@code name} of an annotation holds its default. */
    static boolean unset(Annotation annotation, String name) {
        try {
            Object fallback = annotation.annotationType().getMethod(name).getDefaultValue();
            return fallback != null && fallback.equals(annotation.annotationType().getMethod(name).invoke(annotation));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("@" + annotation.annotationType().getName() + " has no element " + name, e);
        }
    }
}
