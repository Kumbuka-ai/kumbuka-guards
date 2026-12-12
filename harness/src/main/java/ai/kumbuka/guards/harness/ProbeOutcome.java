/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.harness;

import java.util.List;
import java.util.Objects;

/**
 * What one run of a probe against one profile came to.
 *
 * @param probe           the probe class that ran
 * @param profileResource the class path resource of the profile it ran against
 * @param verdict         passed or failed
 * @param testsRun        the number of test methods of the probe that were found
 * @param failures        every failure, empty when the probe passed
 */
public record ProbeOutcome(
        Class<?> probe,
        String profileResource,
        Verdict verdict,
        long testsRun,
        List<Failure> failures) {

    /** Whether the probe passed or failed. */
    public enum Verdict {

        /** Every test of the probe ran and succeeded. */
        PASSED,

        /** At least one test or container failed, was aborted or was skipped. */
        FAILED
    }

    /**
     * One test or container of the probe that did not succeed.
     *
     * @param test    the display name of the test or container
     * @param message the message of its failure
     */
    public record Failure(String test, String message) {

        public Failure {
            Objects.requireNonNull(test, "test");
            Objects.requireNonNull(message, "message");
        }
    }

    public ProbeOutcome {
        Objects.requireNonNull(probe, "probe");
        Objects.requireNonNull(profileResource, "profileResource");
        Objects.requireNonNull(verdict, "verdict");
        failures = List.copyOf(failures);
    }

    /** The failure messages, in the order they were reported. */
    public List<String> messages() {
        return failures.stream().map(Failure::message).toList();
    }
}
