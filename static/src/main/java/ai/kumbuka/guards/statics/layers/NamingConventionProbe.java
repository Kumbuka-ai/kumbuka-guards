/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.layers;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.GuardedClasses;
import ai.kumbuka.guards.statics.SourceTree;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaModifier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A package names the layer; a suffix names the role within it, in both
 * directions; no class is a {@code Store}; an entity is the bare noun in
 * {@code domain} (C2.3).
 *
 * <p>The regulated suffixes and their packages: {@code ...Resource}
 * ({@code adapter.rest}), {@code ...Adapter} ({@code adapter.mcp}),
 * {@code ...Payload} ({@code adapter.payload}), {@code ...Surface}
 * ({@code surface}), {@code ...Service} and {@code ...View} ({@code domain}),
 * {@code ...Repository} ({@code repository}), {@code ...Directory}
 * ({@code platform}). A regulated suffix outside its package is a finding, and
 * so is, by the same reading, a package holding another package's suffix. A
 * class without a regulated suffix is free: a suffix names a role, and not
 * every class has one.
 *
 * <p>Read from the compiled production classes, top-level and nested named
 * classes alike; anonymous and synthetic classes have no name to judge. An
 * entity is a class annotated {@code jakarta.persistence.Entity}.
 *
 * <p>Departures are declared per class, by its fully qualified name.
 */
@ExtendWith(GuardProfileExtension.class)
public final class NamingConventionProbe {

    /** The regulated suffixes of C2.3 and the package each belongs to. */
    public static final Map<String, String> SUFFIX_HOME = suffixes();

    @Test
    void a_suffix_names_its_layer(GuardProfile profile) {
        Findings findings = Findings.of(profile, NamingConventionProbe.class, "C2.3");
        for (JavaClass type : GuardedClasses.of(profile)) {
            if (type.isAnonymousClass() || type.getModifiers().contains(JavaModifier.SYNTHETIC)
                    || type.getSimpleName().isEmpty()) {
                continue;
            }
            String layer = SourceTree.layerOf(profile.basePackage(), type.getPackageName());
            String simple = type.getSimpleName();
            SUFFIX_HOME.forEach((suffix, home) -> {
                if (simple.endsWith(suffix) && !layer.equals(home)) {
                    findings.add(type.getName(), "carries the suffix ..." + suffix + " in " + display(layer)
                        + "; ..." + suffix + " belongs in " + home);
                }
            });
            if (simple.endsWith("Store")) {
                findings.add(type.getName(), "carries the suffix ...Store, which no class carries");
            }
            if (type.isAnnotatedWith("jakarta.persistence.Entity")) {
                if (!layer.equals("domain")) {
                    findings.add(type.getName(), "is an entity in " + display(layer) + "; entities live in domain");
                }
                SUFFIX_HOME.keySet().stream().filter(simple::endsWith).forEach(suffix ->
                    findings.add(type.getName(), "is an entity named with the suffix ..." + suffix
                        + "; an entity is the bare noun"));
            }
        }
        findings.assertNone("a regulated suffix sits in the package it names, no class is a Store, and an entity is "
                + "the bare noun in domain",
            "Move the class into the layer its suffix names, or rename it to say what it is at its own layer; name "
                + "an entity by its noun and keep it in domain.");
    }

    private static String display(String layer) {
        return layer.isEmpty() ? "the base package" : layer;
    }

    private static Map<String, String> suffixes() {
        Map<String, String> homes = new LinkedHashMap<>();
        homes.put("Resource", "adapter.rest");
        homes.put("Adapter", "adapter.mcp");
        homes.put("Payload", "adapter.payload");
        homes.put("Surface", "surface");
        homes.put("Service", "domain");
        homes.put("View", "domain");
        homes.put("Repository", "repository");
        homes.put("Directory", "platform");
        return Collections.unmodifiableMap(homes);
    }
}
