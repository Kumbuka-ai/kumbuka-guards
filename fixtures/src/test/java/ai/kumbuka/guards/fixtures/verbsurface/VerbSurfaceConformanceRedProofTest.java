/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.verbsurface;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.surface.VerbSurfaceConformanceProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link VerbSurfaceConformanceProbe}: red against an undeclared route, declared routes nobody built, an administration route outside its segment, a verb route under it and a missing administration surface, green where both files and the built routes agree, not run and reported so where the profile keeps no scope vocabulary, red where the service carries an administration surface its profile does not name, and red against a declared departure, which the probe admits none of.
 */
class VerbSurfaceConformanceRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/verbsurface/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(VerbSurfaceConformanceProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("VerbSurfaceConformanceProbe (C1.6, C3.5) against fixture: every built route is a row of verb-surface.tsv or administration-surface.tsv, and every row is built")
            .contains("  - ai.kumbuka.guards.fixtures.verbsurface.bad.surface.AdministrationSurface: is absent, and the profile says the service keeps scope vocabulary")
            .contains("  - DELETE /api/{scope}/{selector}/{id}: is built in NoteResource.delete and declared in neither file")
            .contains("  - PATCH /api/{scope}/{selector}/{id}: is declared in the verb surface and not built")
            .contains("  - GET /api/{scope}/admin/oops: is declared in the verb surface and not built")
            .contains("  - GET /api/{scope}/admin/oops: is a route of the verb surface under the reserved segment admin")
            .contains("  - DELETE /api/{scope}/admin/statuses/{name}: is declared in the administration surface and not built")
            .contains("  - POST /api/admin/{scope}/statuses: is a route of the administration surface outside /api/{scope}/admin/")
            .doesNotContain("  - GET /api/{scope}/{selector}:")
            .doesNotContain(":close")
            .doesNotContain("scopes")
            .doesNotContain("helper");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(VerbSurfaceConformanceProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_does_not_run_where_the_condition_is_not_set_and_says_so() {
        ProbeOutcome outcome = ProbeRunner.run(VerbSurfaceConformanceProbe.class, PROFILES + "unswitched.yaml");

        assertThat(outcome.verdict()).as("a probe that does not run is never reported as passed")
            .isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .startsWith("aborted: ")
            .contains("not run against fixture: the profile declares no administration surface (settings.VerbSurfaceConformanceProbe.administrationSurface is not true)");
    }

    @Test
    void the_probe_is_red_where_the_service_carries_an_administration_surface_its_profile_does_not_name() {
        ProbeOutcome outcome = ProbeRunner.run(VerbSurfaceConformanceProbe.class, PROFILES + "unswitched-administered.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .doesNotStartWith("aborted")
            .contains("VerbSurfaceConformanceProbe against fixture: the service carries ai.kumbuka.guards.fixtures.verbsurface.good.surface.AdministrationSurface and its profile does not set settings.VerbSurfaceConformanceProbe.administrationSurface: true");
    }

    @Test
    void the_probe_admits_no_declared_departure_and_says_so() {
        ProbeOutcome outcome = ProbeRunner.run(VerbSurfaceConformanceProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("VerbSurfaceConformanceProbe admits no declared departure");
    }
}
