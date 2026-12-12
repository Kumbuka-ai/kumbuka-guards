/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.identityconfig;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.configuration.IdentityConfigurationGuardProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link IdentityConfigurationGuardProbe}: red against a principal claim other than the subject in two profiles, a literal audience and a missing start check, green against the subject, an audience from its variable and a start check run at the start, and red against a declared departure, which the probe admits none of.
 */
class IdentityConfigurationGuardRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/identityconfig/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(IdentityConfigurationGuardProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("IdentityConfigurationGuardProbe (C15.1, C15.2) against fixture: the shipped configuration pins the principal to sub and reads the audience from FIXTURE_OIDC_AUDIENCE")
            .contains("  - quarkus.oidc.token.principal-claim: is 'preferred_username'; the acting identity is the token's subject, sub")
            .contains("  - %prod.quarkus.oidc.token.principal-claim: is 'upn'")
            .contains("  - quarkus.oidc.token.audience: is 'kumbuka-fixture'; the audience comes from FIXTURE_OIDC_AUDIENCE")
            .contains("  - ai.kumbuka.guards.fixtures.identityconfig.bad.surface.IdentityConfigurationGuard: is absent; C15.2 has the start refused by this class")
            .doesNotContain("is not set");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(IdentityConfigurationGuardProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_admits_no_declared_departure_and_says_so() {
        ProbeOutcome outcome = ProbeRunner.run(IdentityConfigurationGuardProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("IdentityConfigurationGuardProbe admits no declared departure");
    }
}
