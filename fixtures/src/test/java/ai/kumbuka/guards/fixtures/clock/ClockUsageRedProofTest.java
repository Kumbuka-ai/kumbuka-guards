/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.clock;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.time.ClockUsageProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link ClockUsageProbe}: red against the planted reads and
 * stamps with the expected message, green against the sound case, green
 * against the planted defects once they are declared, and red against a
 * declared departure the service no longer makes.
 */
class ClockUsageRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/clock/";
    private static final String LEASE = "ai.kumbuka.guards.fixtures.clock.bad.domain.Lease";

    @Test
    void the_probe_is_red_against_the_planted_reads_and_stamps() {
        ProbeOutcome outcome = ProbeRunner.run(ClockUsageProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .startsWith("ClockUsageProbe (C20.1) against fixture: the current time is read from one injected "
                + "java.time.Clock")
            .contains("  - " + LEASE + ": reads the time past the clock: Instant.now() (line ")
            .contains("  - " + LEASE + ": reads the time past the clock: System.currentTimeMillis() (line ")
            .contains("  - " + LEASE + ": reads the time past the clock: Clock.systemUTC(), outside the producer")
            .contains("  - task.updated_at default: a column default sets the token to a time of the database (V1)")
            .contains("  - task.updated_at trigger task_stamp: the trigger task_stamp sets the token to a time of the "
                + "database (V2)")
            .contains("Inject java.time.Clock and read it")
            .contains("declare the departure in kumbuka-guards.yaml under exceptions with guard ClockUsageProbe")
            .doesNotContain("ServiceClock:")
            .doesNotContain("created_at")
            .doesNotContain("Instant.now(java.time.Clock)");
        assertThat(outcome.messages().get(0).lines().filter(line -> line.startsWith("  - " + LEASE)))
            .as("the call, the method reference, the millisecond counter and the system clock: four reads")
            .hasSize(4);
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(ClockUsageProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defects_once_they_are_declared() {
        ProbeOutcome outcome = ProbeRunner.run(ClockUsageProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
    }

    @Test
    void the_probe_is_red_against_a_departure_the_service_no_longer_makes() {
        ProbeOutcome outcome = ProbeRunner.run(ClockUsageProbe.class, PROFILES + "good-stale.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("The profile declares departures from ClockUsageProbe that the service no longer makes; "
                + "remove these entries")
            .contains("  - task.updated_at default");
    }
}
