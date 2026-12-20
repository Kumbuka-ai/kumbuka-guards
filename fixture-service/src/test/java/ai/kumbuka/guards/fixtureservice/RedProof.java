/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The three cases every black-box probe is held to against the fixture
 * service: red against its planted defect, naming that defect and nothing
 * else; green against the sound service; and red where the profile declares a
 * departure the probe does not admit, or one the service no longer makes.
 */
final class RedProof {

    /** The profile of the sound fixture service. */
    static final String SOUND = "profiles/clean.yaml";

    private RedProof() {
    }

    /**
     * {@code probe} is red against the defect of {@code profile}: every test
     * fails, one message names {@code expected}, and every finding of every
     * message carries {@code everyFinding}, so that nothing but the planted
     * defect is reported.
     */
    static ProbeOutcome red(Class<?> probe, String profile, String expected, String everyFinding) {
        return red(ProbeRunner.run(probe, profile), probe, profile, expected, everyFinding);
    }

    /** {@code probe} is red against the defect of {@code profile}, run with the probe fixture {@code fixture}. */
    static ProbeOutcome red(Class<?> probe, String profile, String fixture, String expected, String everyFinding) {
        return red(ProbeRunner.run(probe, profile, Map.of("kumbuka.guards.probe-fixture", fixture)), probe, profile,
            expected, everyFinding);
    }

    private static ProbeOutcome red(ProbeOutcome outcome, Class<?> probe, String profile, String expected,
                                    String everyFinding) {
        assertThat(outcome.verdict()).as("%s against %s", probe.getSimpleName(), profile)
            .isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.failures()).as("every test of %s fails", probe.getSimpleName())
            .hasSize((int) outcome.testsRun());
        assertThat(outcome.messages()).as("the message names the planted defect").anySatisfy(message ->
            assertThat(message).contains(probe.getSimpleName() + " (").contains(" against fixture: ").contains(expected));
        for (String message : outcome.messages()) {
            List<String> findings = message.lines().filter(line -> line.startsWith("  - ")).toList();
            assertThat(findings).as("the findings of %s", probe.getSimpleName()).isNotEmpty()
                .allSatisfy(finding -> assertThat(finding).contains(everyFinding));
        }
        return outcome;
    }

    /** {@code probe} is green against the sound fixture service, every test of it run. */
    static void green(Class<?> probe) {
        ProbeOutcome outcome = ProbeRunner.run(probe, SOUND);
        assertThat(outcome.failures()).as("%s against the sound service", probe.getSimpleName()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
    }

    /** {@code probe} is green against the sound fixture service run with the probe fixture {@code fixture}. */
    static void green(Class<?> probe, String fixture) {
        ProbeOutcome outcome = withFixture(probe, fixture);
        assertThat(outcome.failures()).as("%s against the sound service with %s", probe.getSimpleName(), fixture)
            .isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
    }

    /** {@code probe} reports the departure its declared profile declares, with {@code expected}. */
    static void declared(Class<?> probe, String expected) {
        ProbeOutcome outcome = ProbeRunner.run(probe, "profiles/declared/" + probe.getSimpleName() + ".yaml");
        assertThat(outcome.verdict()).as("%s with a declared departure", probe.getSimpleName())
            .isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).allSatisfy(message -> assertThat(message).contains(expected));
    }

    /** {@code probe} reports that it admits no declared departure. */
    static void admitsNone(Class<?> probe) {
        declared(probe, probe.getSimpleName() + " admits no declared departure");
    }

    /** {@code probe} run against the sound service with another probe fixture. */
    static ProbeOutcome withFixture(Class<?> probe, String fixture) {
        return ProbeRunner.run(probe, SOUND, Map.of("kumbuka.guards.probe-fixture", fixture));
    }
}
