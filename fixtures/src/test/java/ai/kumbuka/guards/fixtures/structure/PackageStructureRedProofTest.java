/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.structure;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.layers.PackageStructureProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link PackageStructureProbe}: red against a ninth package and a class directly in the base package, green against the eight packages, and green against the planted defects once they are declared.
 */
class PackageStructureRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/structure/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(PackageStructureProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("PackageStructureProbe (C2.1) against fixture: every class sits in one of [adapter.mcp, adapter.payload, adapter.rest, domain, platform, repository, surface, tenancy]")
            .contains("  - helpers: holds ai.kumbuka.guards.fixtures.structure.bad.helpers.Util, and is none of the eight packages")
            .contains("  - (base package): holds ai.kumbuka.guards.fixtures.structure.bad.Application, and is none of the eight packages")
            .doesNotContain("  - domain:")
            .doesNotContain("  - adapter.rest:");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(PackageStructureProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(PackageStructureProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
    }
}
