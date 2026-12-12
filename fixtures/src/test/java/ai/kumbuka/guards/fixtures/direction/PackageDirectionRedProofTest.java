/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.direction;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.layers.PackageDirectionProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link PackageDirectionProbe}: red against a cycle between the surface and an adapter and a tenancy class that depends on the domain, green where only the admitted coupling of domain and repository stands, and green against the planted defects once they are declared.
 */
class PackageDirectionRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/direction/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(PackageDirectionProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("PackageDirectionProbe (C2.2) against fixture: the dependencies between the packages point one way")
            .contains("  - adapter.rest <-> surface: the packages depend on each other in a cycle: adapter.rest -> surface (NotePayload uses VerbSurface); surface -> adapter.rest (VerbSurface uses NotePayload);")
            .contains("  - surface -> adapter.rest: the verb surface depends on an adapter: VerbSurface uses NotePayload")
            .contains("  - tenancy -> domain: tenancy depends on its own service: TenantFilter uses Note")
            .doesNotContain("domain <-> repository");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(PackageDirectionProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(PackageDirectionProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
    }
}
