/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.logaccess;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.logging.LogFacadeAccessProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link LogFacadeAccessProbe}: red against a class that calls the logger past the facades, one that holds a logger, one that prints to the console and a facade that hands a logger an exception; green against facades alone; green against the planted classes once they are declared.
 */
class LogFacadeAccessRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/logaccess/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(LogFacadeAccessProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("LogFacadeAccessProbe (C13.1, C13.2) against fixture: only ")
            .contains("  - ai.kumbuka.guards.fixtures.logaccess.bad.domain.NoteService: calls org.jboss.logging.Logger.getLogger past the facades (line ")
            .contains("  - ai.kumbuka.guards.fixtures.logaccess.bad.domain.NoteService: calls org.jboss.logging.Logger.info past the facades (line ")
            .contains("  - ai.kumbuka.guards.fixtures.logaccess.bad.domain.NoteService: writes to System.out (line ")
            .contains("  - ai.kumbuka.guards.fixtures.logaccess.bad.repository.NoteRepository: holds a logger in NoteRepository.held")
            .contains("  - ai.kumbuka.guards.fixtures.logaccess.bad.surface.PlatformLog: hands an exception to org.jboss.logging.Logger.error(java.lang.Object, java.lang.Throwable) (line ")
            .contains("Add a method with a constant message and typed parameters to PlatformLog or TenancyLog")
            .doesNotContain("TenancyLog:")
            .doesNotContain("PlatformLog: calls");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(LogFacadeAccessProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(LogFacadeAccessProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
    }
}
