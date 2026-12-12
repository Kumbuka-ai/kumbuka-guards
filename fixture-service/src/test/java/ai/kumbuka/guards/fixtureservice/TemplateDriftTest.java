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
import ai.kumbuka.guards.statics.templates.TemplateDriftProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The fixture service is the first consumer of the canonical sources: it
 * carries the copies the sync tool writes for its profile (service
 * {@code fixture}, base package {@code ai.kumbuka.guards.fixtureservice}), and
 * the drift probe is green against its source tree. Its image runs the copies
 * of {@code tenancy.TenantMigrationCallback}, {@code tenancy.TenancyConfigurationGuard},
 * {@code tenancy.TenantRequestFilter} and {@code surface.CanonicalJson}, so the
 * black-box probes measure them as a caller sees them. The red proof of the
 * probe is {@code TemplateDriftRedProofTest} in the module fixtures.
 */
class TemplateDriftTest {

    @Test
    void the_drift_probe_is_green_against_the_copies_the_fixture_service_carries() {
        ProbeOutcome outcome = ProbeRunner.run(TemplateDriftProbe.class, "profiles/clean.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }
}
