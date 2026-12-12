/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.logconfig;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.logging.LogConfigProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link LogConfigProbe}: red against a console format without the request id and a profile's format with the exception, green against the contract's format, and red against a declared departure, which the probe admits none of.
 */
class LogConfigRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/logconfig/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(LogConfigProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("LogConfigProbe (C13.1, C13.2) against fixture: every log format in ")
            .contains("  - %prod.quarkus.log.console.format: is '%d{HH:mm:ss} %-5p [%c{2.}] (%t) [%X{request_id}] %s%e%n'")
            .contains("  - quarkus.log.console.format: is '%d{HH:mm:ss} %-5p [%c{2.}] (%t) %s%n'")
            .contains("Set each of them to %d{HH:mm:ss} %-5p [%c{2.}] (%t) [%X{request_id}] %s%n as the contract writes it.")
            .doesNotContain("quarkus.log.file.format")
            .doesNotContain("quarkus.log.level");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(LogConfigProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_admits_no_declared_departure_and_says_so() {
        ProbeOutcome outcome = ProbeRunner.run(LogConfigProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("LogConfigProbe admits no declared departure");
    }
}
