/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics;

import com.tngtech.archunit.core.domain.JavaClass;

import java.util.Optional;

/**
 * Loads a class of the service for the probes that read it by reflection.
 *
 * <p>Loaded without initialising: reflection over constants, methods and
 * annotations needs the class linked, and initialising an application class
 * from a probe would run code the service runs only under its container.
 */
public final class ServiceClasses {

    private ServiceClasses() {
    }

    /** The class named {@code name}, where it is on the class path. */
    public static Optional<Class<?>> find(String name) {
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        try {
            return Optional.of(Class.forName(name, false, loader != null ? loader : ServiceClasses.class.getClassLoader()));
        } catch (ClassNotFoundException | LinkageError absent) {
            return Optional.empty();
        }
    }

    /** The class {@code type} stands for; refused when it cannot be loaded. */
    public static Class<?> load(JavaClass type) {
        return find(type.getName()).orElseThrow(() -> new IllegalStateException(type.getName()
            + " was imported from its class file and cannot be loaded; the probe runs on the test class path "
            + "of the service, where every class of it is loadable"));
    }

    /** The top-level class a class belongs to: {@code PlatformLog$Count} belongs to {@code PlatformLog}. */
    public static String topLevelOf(String name) {
        int nested = name.indexOf('$');
        return nested < 0 ? name : name.substring(0, nested);
    }
}
