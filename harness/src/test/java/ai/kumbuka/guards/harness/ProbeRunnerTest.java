/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.harness;

import ai.kumbuka.guards.core.GuardProfileException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The harness reports a probe's outcome against the profile it is given, and only that profile. */
class ProbeRunnerTest {

    @Test
    void reports_a_pass_against_the_profile_the_probe_accepts() {
        ProbeOutcome outcome = ProbeRunner.run(ServiceNameProbe.class, "harness/alpha.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
        assertThat(outcome.failures()).isEmpty();
    }

    @Test
    void reports_a_failure_with_its_message_against_the_profile_the_probe_refuses() {
        ProbeOutcome outcome = ProbeRunner.run(ServiceNameProbe.class, "harness/beta.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.failures()).singleElement().satisfies(failure -> {
            assertThat(failure.test()).isEqualTo("the_service_is_alpha(GuardProfile)");
            assertThat(failure.message()).contains("[the service of the profile]", "\"beta\"");
        });
    }

    @Test
    void keeps_the_profiles_of_concurrent_runs_apart() {
        List<CompletableFuture<ProbeOutcome>> runs = IntStream.range(0, 8)
            .mapToObj(i -> CompletableFuture.supplyAsync(
                () -> ProbeRunner.run(ServiceNameProbe.class, i % 2 == 0 ? "harness/alpha.yaml" : "harness/beta.yaml")))
            .toList();

        for (int i = 0; i < runs.size(); i++) {
            assertThat(runs.get(i).join().verdict()).as("run %d", i)
                .isEqualTo(i % 2 == 0 ? ProbeOutcome.Verdict.PASSED : ProbeOutcome.Verdict.FAILED);
        }
    }

    @Test
    void hands_the_probe_the_configuration_of_its_own_run() {
        ProbeOutcome configured = ProbeRunner.run(ConfigurationProbe.class, "harness/alpha.yaml",
            Map.of(ConfigurationProbe.PARAMETER, "set"));
        ProbeOutcome unconfigured = ProbeRunner.run(ConfigurationProbe.class, "harness/alpha.yaml");

        assertThat(configured.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(unconfigured.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(unconfigured.messages()).singleElement().asString().contains("no " + ConfigurationProbe.PARAMETER);
    }

    @Test
    void counts_a_skipped_test_as_a_failure() {
        ProbeOutcome outcome = ProbeRunner.run(DisabledProbe.class, "harness/alpha.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).containsExactly("skipped: stands for a probe that was switched off");
    }

    @Test
    void counts_a_probe_skipped_as_a_whole_as_a_failure_with_its_reason() {
        ProbeOutcome outcome = ProbeRunner.run(WholeDisabledProbe.class, "harness/alpha.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.testsRun()).isZero();
        assertThat(outcome.messages()).containsExactly("skipped: stands for a probe the profile does not bind");
    }

    @Test
    void refuses_a_probe_without_a_test() {
        assertThatThrownBy(() -> ProbeRunner.run(EmptyProbe.class, "harness/alpha.yaml"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("ran no test against harness/alpha.yaml");
    }

    @Test
    void refuses_a_fixture_profile_the_kit_cannot_read() {
        assertThatThrownBy(() -> ProbeRunner.run(ServiceNameProbe.class, "harness/absent.yaml"))
            .isInstanceOf(GuardProfileException.class)
            .hasMessage("guard profile 'harness/absent.yaml': not found on the class path");
    }
}
