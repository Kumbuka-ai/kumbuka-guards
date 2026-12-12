/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;

import java.util.Optional;

/**
 * Loads a class of the service for the probes that read it by reflection.
 *
 * <p>Only classes the import of the profile's base package found are loaded,
 * through ArchUnit's {@link JavaClass#reflect()}, which links a class without
 * initialising it: reflection over constants, methods and annotations needs the
 * class linked, and initialising an application class from a probe would run
 * code the service runs only under its container. No name from elsewhere is
 * turned into a class.
 */
public final class ServiceClasses {

    private ServiceClasses() {
    }

    /** The class named {@code name}, where the import {@code classes} holds it. */
    public static Optional<Class<?>> find(JavaClasses classes, String name) {
        return classes.contain(name) ? Optional.of(load(classes.get(name))) : Optional.empty();
    }

    /** The class {@code type} stands for; refused when it cannot be loaded. */
    public static Class<?> load(JavaClass type) {
        try {
            return type.reflect();
        } catch (RuntimeException | LinkageError unloadable) {
            throw new IllegalStateException(type.getName() + " was imported from its class file and cannot be "
                + "loaded; the probe runs on the test class path of the service, where every class of it is loadable",
                unloadable);
        }
    }

    /** The top-level class a class belongs to: {@code PlatformLog$Count} belongs to {@code PlatformLog}. */
    public static String topLevelOf(String name) {
        int nested = name.indexOf('$');
        return nested < 0 ? name : name.substring(0, nested);
    }
}
