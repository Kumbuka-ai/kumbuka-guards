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
import ai.kumbuka.guards.statics.ServiceClasses;
import ai.kumbuka.guards.statics.SourceTree;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * A request travels adapter, entry class, domain service, repository, and
 * nothing stands between the adapter and the entry class (C1.1, C1.6, C4.8).
 *
 * <p>The entry classes are the two the contract names, {@code surface.VerbSurface}
 * and, in a service that keeps scope vocabulary, {@code surface.AdministrationSurface}.
 * A class of {@code surface} <em>makes a call</em> when it depends on a class
 * of {@code domain} whose name ends in {@code Service}, or on an entry class.
 * Read from what the compiled classes depend on, never from a list of
 * forbidden names, so a router that comes back under another name is caught
 * by what it does. Three statements are held:
 *
 * <ol>
 *   <li>no class of {@code surface} but the entry classes makes a call;</li>
 *   <li>no adapter depends on a class of {@code surface} that makes a call,
 *       the entry classes excepted;</li>
 *   <li>no class of {@code adapter.mcp} depends on the administration
 *       surface: no tool administers scope vocabulary.</li>
 * </ol>
 *
 * <p>The verb surface must be found, or the probe judges a tree without the
 * class every request passes. Nested classes count as their top-level class.
 *
 * <p>Departures are declared per offence, as the message lists its target:
 * {@code surface.X}, {@code adapter.rest.Y -> surface.X}.
 */
@ExtendWith(GuardProfileExtension.class)
public final class EntryPathProbe {

    /** The class every verb enters by (C1.1). */
    public static final String VERB_SURFACE = "surface.VerbSurface";

    /** The entry by which scope vocabulary is kept (C1.6). */
    public static final String ADMINISTRATION_SURFACE = "surface.AdministrationSurface";

    private static final Set<String> ENTRY_CLASSES = Set.of(VERB_SURFACE, ADMINISTRATION_SURFACE);

    @Test
    void nothing_stands_between_an_adapter_and_an_entry_class(GuardProfile profile) {
        String base = profile.basePackage();
        JavaClasses classes = GuardedClasses.of(profile);
        Findings findings = Findings.of(profile, EntryPathProbe.class, "C1.1, C1.6, C4.8");
        if (!classes.contain(base + "." + VERB_SURFACE)) {
            findings.add(VERB_SURFACE, "is absent; every request enters the service by it (C1.1)");
        }
        Map<String, String> calling = new LinkedHashMap<>();
        for (JavaClass type : classes) {
            String name = relative(base, ServiceClasses.topLevelOf(type.getName()));
            if (!inLayer(name, "surface") || ENTRY_CLASSES.contains(name)) {
                continue;
            }
            reason(base, type).ifPresent(why -> calling.putIfAbsent(name, why));
        }
        calling.forEach((name, why) -> findings.add(name, "makes a call beside the entry classes: " + why));
        for (JavaClass type : classes) {
            String name = relative(base, ServiceClasses.topLevelOf(type.getName()));
            if (!inLayer(name, "adapter")) {
                continue;
            }
            for (Dependency dependency : type.getDirectDependenciesFromSelf()) {
                String target = relative(base, ServiceClasses.topLevelOf(dependency.getTargetClass().getName()));
                if (calling.containsKey(target)) {
                    findings.add(name + " -> " + target, "the adapter passes the entry classes by a class that makes "
                        + "a call (" + type.getSimpleName() + " uses " + dependency.getTargetClass().getSimpleName() + ")");
                }
                if (inLayer(name, "adapter.mcp") && target.equals(ADMINISTRATION_SURFACE)) {
                    findings.add(name + " -> " + target, "the MCP adapter reaches the administration surface ("
                        + type.getSimpleName() + " uses " + dependency.getTargetClass().getSimpleName() + ")");
                }
            }
        }
        findings.assertNone("no class but VerbSurface and AdministrationSurface makes a call, every adapter calls an "
                + "entry class directly, and the MCP adapter never reaches AdministrationSurface",
            "Fold the class into the entry class it stands in front of, and move form checks into the adapter; keep "
                + "the administration of scope vocabulary on the REST adapter.");
    }

    /** Why a class of the surface makes a call, where it does. */
    private static Optional<String> reason(String base, JavaClass type) {
        for (Dependency dependency : type.getDirectDependenciesFromSelf()) {
            JavaClass target = dependency.getTargetClass();
            String name = relative(base, ServiceClasses.topLevelOf(target.getName()));
            if (ENTRY_CLASSES.contains(name)) {
                return Optional.of(type.getSimpleName() + " uses " + target.getSimpleName());
            }
            if (name.startsWith("domain.") && name.indexOf('.', "domain.".length()) < 0 && name.endsWith("Service")) {
                return Optional.of(type.getSimpleName() + " uses " + target.getSimpleName());
            }
        }
        return Optional.empty();
    }

    private static String relative(String base, String name) {
        return SourceTree.layerOf(base, name);
    }

    private static boolean inLayer(String relativeName, String layer) {
        return relativeName.startsWith(layer + ".");
    }
}
