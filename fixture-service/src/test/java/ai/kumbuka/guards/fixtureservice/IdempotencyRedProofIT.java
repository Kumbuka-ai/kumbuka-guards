/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.probes.wire.IdempotencyProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link IdempotencyProbe} against the fixture service: red against the idempotency key ignored
 * ({@code FIXTURE_DEFECT=idempotency}), green against the sound service, and red
 * where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class IdempotencyRedProofIT {

    @Test
    void red_against_idempotency() {
        RedProof.red(IdempotencyProbe.class, "profiles/idempotency.yaml",
            "REST create repeated under its key: answered 201",
            "create");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(IdempotencyProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(IdempotencyProbe.class);
    }

    @Test
    void without_a_remove_in_the_fixture_the_case_of_a_gone_object_is_aborted_and_never_passed() {
        ProbeOutcome outcome = RedProof.withFixture(IdempotencyProbe.class, "kumbuka-guards-probe-without-remove.yaml");
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).containsExactly("aborted: Assumption failed: the probe fixture names no remove, "
            + "so whether a repeat after the removal is refused is not measured; name the call that removes an object "
            + "under calls.remove");
    }
}
