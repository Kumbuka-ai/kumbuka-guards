/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.core;

import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The manifests of the profiles are closed against the probes the kit builds:
 * every probe a manifest names is built, and every built probe is bound by a
 * profile or listed, with its reason, as bound by none.
 */
class ProfileManifestTest {

    private static final String HEADER = ProfileManifest.HEADER + "\n";

    @Test
    void the_manifests_are_closed_against_the_probes_the_kit_builds() {
        assertThat(ProfileManifest.violations(ProfileManifest.all(), ProfileManifest.unbound(), BuiltProbes.all()))
            .isEmpty();
    }

    @Test
    void each_profile_binds_what_its_manifest_says_and_nothing_by_default() {
        Map<ProfileKind, ProfileManifest> manifests = ProfileManifest.all();

        assertThat(manifests.get(ProfileKind.SERVICE).bindings()).as("the service binds every probe of the kit")
            .hasSameSizeAs(BuiltProbes.all());
        assertThat(manifests.get(ProfileKind.ROUTER).binds("SharedCodeTableProbe")).isFalse();
        assertThat(manifests.get(ProfileKind.ROUTER).binds("RefusalReasonFormProbe")).isTrue();
        assertThat(manifests.get(ProfileKind.EDITION).binds("EnterpriseCatalogueAbsenceProbe")).isFalse();
        assertThat(manifests.get(ProfileKind.EDITION).binds("ScopeIsolationProbe"))
            .as("the profile edition binds the black-box probes, against its composed image").isTrue();
        assertThat(manifests.get(ProfileKind.SERVICE).binding("VerbSurfaceConformanceProbe")).get()
            .satisfies(binding -> {
                assertThat(binding.conditional()).isTrue();
                assertThat(binding.condition()).contains("administrationSurface");
                assertThat(binding.className()).isEqualTo("ai.kumbuka.guards.statics.surface.VerbSurfaceConformanceProbe");
            });
        assertThat(ProfileManifest.className("wire.RequestIdProbe")).isEqualTo("ai.kumbuka.guards.probes.wire.RequestIdProbe");
    }

    @Test
    void the_closure_reports_a_probe_in_a_manifest_that_the_kit_does_not_build() {
        Map<ProfileKind, ProfileManifest> manifests = planted(HEADER
            + "time.ClockUsageProbe\tevery\t\n"
            + "time.PlantedAbsentProbe\tevery\t\n");

        assertThat(ProfileManifest.violations(manifests, List.of(), List.of("time.ClockUsageProbe")))
            .as("RED STATE, observed: a manifest that names a probe the kit does not build is reported")
            .containsExactly("time.PlantedAbsentProbe stands in the manifest of the profile service and is no probe "
                + "the kit builds");
    }

    @Test
    void the_closure_reports_a_built_probe_that_no_profile_binds() {
        Map<ProfileKind, ProfileManifest> manifests = planted(HEADER + "time.ClockUsageProbe\tevery\t\n");

        assertThat(ProfileManifest.violations(manifests, List.of(),
                List.of("time.ClockUsageProbe", "layers.PlantedUnboundProbe")))
            .as("RED STATE, observed: a built probe that no manifest binds and no reason excuses is reported")
            .singleElement().asString()
            .startsWith("layers.PlantedUnboundProbe is built and bound by no profile");
        assertThat(ProfileManifest.violations(manifests,
                ProfileManifest.parseUnbound(ProfileManifest.UNBOUND_HEADER
                    + "\nlayers.PlantedUnboundProbe\tbinds no repository yet\n"),
                List.of("time.ClockUsageProbe", "layers.PlantedUnboundProbe")))
            .as("the same probe, listed with its reason").isEmpty();
    }

    @Test
    void the_closure_reports_an_unbound_probe_that_a_profile_binds() {
        Map<ProfileKind, ProfileManifest> manifests = planted(HEADER + "time.ClockUsageProbe\tevery\t\n");

        assertThat(ProfileManifest.violations(manifests,
                ProfileManifest.parseUnbound(ProfileManifest.UNBOUND_HEADER + "\ntime.ClockUsageProbe\tnone\n"),
                List.of("time.ClockUsageProbe")))
            .containsExactly("time.ClockUsageProbe stands in the list of unbound probes and is bound by a profile");
    }

    @Test
    void a_manifest_is_refused_where_a_row_cannot_be_a_binding() {
        assertThatThrownBy(() -> ProfileManifest.parse(ProfileKind.ROUTER, HEADER + "time.ClockUsageProbe\talways\t\n"))
            .hasMessageContaining("'always' is no binding");
        assertThatThrownBy(() -> ProfileManifest.parse(ProfileKind.ROUTER, HEADER
                + "surface.VerbSurfaceConformanceProbe\tconditional\t\n"))
            .hasMessageContaining("names no condition");
        assertThatThrownBy(() -> ProfileManifest.parse(ProfileKind.ROUTER, HEADER
                + "time.ClockUsageProbe\tevery\t\ntime.ClockUsageProbe\tevery\t\n"))
            .hasMessageContaining("is bound twice");
        assertThatThrownBy(() -> ProfileManifest.parse(ProfileKind.ROUTER, HEADER + "ClockUsageProbe\tevery\t\n"))
            .hasMessageContaining("is not written <package>.<Name>Probe");
        assertThatThrownBy(() -> ProfileManifest.parseUnbound(ProfileManifest.UNBOUND_HEADER
                + "\ntime.ClockUsageProbe\t\n"))
            .hasMessageContaining("unbound without a reason");
    }

    private static Map<ProfileKind, ProfileManifest> planted(String service) {
        Map<ProfileKind, ProfileManifest> manifests = new EnumMap<>(ProfileKind.class);
        manifests.put(ProfileKind.SERVICE, ProfileManifest.parse(ProfileKind.SERVICE, service));
        manifests.put(ProfileKind.ROUTER, ProfileManifest.parse(ProfileKind.ROUTER, HEADER));
        manifests.put(ProfileKind.EDITION, ProfileManifest.parse(ProfileKind.EDITION, HEADER));
        return manifests;
    }
}
