/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.tenancyconfig;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.configuration.TenancyConfigurationGuardProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link TenancyConfigurationGuardProbe}: red against a tenant default, a value in a profile, a key whose variable the file never names and a start check nothing runs, green against a configuration that reads the tenant from its variable alone, and red against a declared departure, which the probe admits none of.
 */
class TenancyConfigurationGuardRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/tenancyconfig/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(TenancyConfigurationGuardProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("TenancyConfigurationGuardProbe (C19.2) against fixture: the shipped configuration supplies no tenant of its own")
            .contains("  - %test.fixture.tenant-id: is '00000000-0000-0000-0000-000000000002'; the tenant comes from FIXTURE_TENANT_ID alone, with no default and no sentinel")
            .contains("  - fixture.tenant-id: is '${FIXTURE_TENANT_ID:00000000-0000-0000-0000-000000000001}'")
            .contains("  - fixture.scope-id variable: the configuration does not name FIXTURE_SCOPE_ID")
            .contains("  - ai.kumbuka.guards.fixtures.tenancyconfig.bad.tenancy.TenancyConfigurationGuard: observes no StartupEvent and carries no @Startup")
            .doesNotContain("quarkus.log.level")
            .doesNotContain("fixture.tenant-id variable");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(TenancyConfigurationGuardProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_admits_no_declared_departure_and_says_so() {
        ProbeOutcome outcome = ProbeRunner.run(TenancyConfigurationGuardProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("TenancyConfigurationGuardProbe admits no declared departure");
    }
}
