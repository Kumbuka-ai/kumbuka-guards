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
import ai.kumbuka.guards.statics.surface.VerbSurfaceConformanceProbe;
import com.tngtech.archunit.core.domain.JavaClass;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * The classes every service has carry the same name in every service (C2.4),
 * and the keyset clause lives in {@code repository} (C9.3).
 *
 * <p>The list is the contract's, held here and not read from any tree: a list
 * derived from the service would accept whatever the service calls things. It
 * is C2.4 in the contract's order, then the tenancy template of C19.1.
 * {@code AdministrationSurface} is on it for a service that keeps scope
 * vocabulary (C1.6), which its profile says with
 * {@code settings.VerbSurfaceConformanceProbe.administrationSurface: true}.
 *
 * <p>Presence by simple name among the production classes, nested ones
 * included, as the rule states it; where each class lives is the business of
 * the package and naming probes, with the one place C9.3 fixes.
 *
 * <p>Departures are declared per class, by its simple name.
 */
@ExtendWith(GuardProfileExtension.class)
public final class SharedClassNamesProbe {

    /** C2.4, then the tenancy template of C19.1. */
    public static final List<String> SHARED = List.of(
        "VerbSurface", "AddressParser", "RefusalCode", "RefusalCatalogueGuard", "RefusalMapper",
        "UnexpectedFailures", "SurfaceDeclaration", "DeclarationResource", "WhoamiResource",
        "McpAdapter", "ScopeDirectory", "ScopeAccessRepository", "PageRequest", "Page",
        "PageCursor", "SortKey", "KeysetClause", "IdentityConfigurationGuard",
        "TenantBound", "TenantBindingInterceptor", "TenantDatabaseBinding",
        "TenantMigrationCallback", "TenancyConfigurationGuard", "TenantRequestFilter");

    /** The class C1.6 adds for a service that keeps scope vocabulary. */
    public static final String ADMINISTRATION_SURFACE = "AdministrationSurface";

    @Test
    void every_shared_class_is_present_by_its_shared_name(GuardProfile profile) {
        Findings findings = Findings.of(profile, SharedClassNamesProbe.class, "C2.4, C9.3");
        Map<String, List<String>> present = new LinkedHashMap<>();
        for (JavaClass type : GuardedClasses.of(profile)) {
            if (!type.getSimpleName().isEmpty()) {
                present.computeIfAbsent(type.getSimpleName(), name -> new ArrayList<>())
                    .add(SourceTree.layerOf(profile.basePackage(), type.getPackageName()));
            }
        }
        List<String> expected = new ArrayList<>(SHARED);
        if (VerbSurfaceConformanceProbe.keepsAnAdministrationSurface(profile)) {
            expected.add(1, ADMINISTRATION_SURFACE);
        }
        for (String name : expected) {
            if (!present.containsKey(name)) {
                findings.add(name, "is absent; every service carries it under this name");
            }
        }
        List<String> keyset = present.getOrDefault("KeysetClause", List.of());
        if (!keyset.isEmpty() && !keyset.contains("repository")) {
            findings.add("KeysetClause", "sits in " + new TreeSet<>(keyset) + "; C9.3 keeps it in repository");
        }
        findings.assertNone("every class of C2.4 and the tenancy template of C19.1 is present by its shared name",
            "Add or rename the class, so that a reader who knows one service finds the same thing in the next.");
    }
}
