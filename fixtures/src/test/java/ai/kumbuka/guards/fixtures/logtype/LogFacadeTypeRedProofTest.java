/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.logtype;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.logging.LogFacadeTypeProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link LogFacadeTypeProbe}: red against a facade method that takes a String and an allowed type with a public factory from a UUID, green against facades whose types are closed, and green against the planted defects once they are declared.
 */
class LogFacadeTypeRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/logtype/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(LogFacadeTypeProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("LogFacadeTypeProbe (C13.2) against fixture: every parameter of a log facade is one of the platform's types")
            .contains("  - PlatformLog.said(java.lang.String): takes a type a request could fill")
            .contains("  - ScopeId: of(java.util.UUID) builds one from a value a caller could choose")
            .contains("Take one of the platform's types")
            .doesNotContain("VerbName:")
            .doesNotContain("TenantId:")
            .doesNotContain("PlatformLog.written");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(LogFacadeTypeProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(LogFacadeTypeProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
    }
}
