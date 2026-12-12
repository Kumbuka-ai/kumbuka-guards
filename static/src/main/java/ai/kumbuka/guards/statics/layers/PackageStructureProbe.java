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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Set;
import java.util.TreeSet;

/**
 * The eight packages, and nothing beside them (C2.1).
 *
 * <p>Every production class under the base package sits in one of
 * {@code adapter.rest}, {@code adapter.mcp}, {@code adapter.payload},
 * {@code surface}, {@code domain}, {@code repository}, {@code platform} and
 * {@code tenancy}. A ninth package, or a class directly in the base package,
 * leaves a class with no layer a reader can read off its name. A service may
 * be missing one of the eight: absence is no defect, a stranger is.
 *
 * <p>The list is the contract's, held here, not a scan of the tree: a tree
 * scanned for its own packages would accept any tree at all.
 *
 * <p>Departures are declared per package, relative to the base package (the
 * empty package is written {@code (base package)}).
 */
@ExtendWith(GuardProfileExtension.class)
public final class PackageStructureProbe {

    /** The eight packages of C2.1. */
    public static final Set<String> LAYERS = Set.of("adapter.rest", "adapter.mcp", "adapter.payload", "surface",
        "domain", "repository", "platform", "tenancy");

    @Test
    void every_class_sits_in_one_of_the_eight_packages(GuardProfile profile) {
        Findings findings = Findings.of(profile, PackageStructureProbe.class, "C2.1");
        for (JavaClass type : GuardedClasses.of(profile)) {
            String layer = SourceTree.layerOf(profile.basePackage(), type.getPackageName());
            if (!LAYERS.contains(layer)) {
                findings.add(layer.isEmpty() ? "(base package)" : layer, "holds " + type.getName()
                    + ", and is none of the eight packages");
            }
        }
        findings.assertNone("every class sits in one of " + new TreeSet<>(LAYERS),
            "Move the class into the layer it belongs to; a ninth layer comes into existence in the contract first, "
                + "not in the tree.");
    }
}
