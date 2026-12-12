/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.profiles;

import ai.kumbuka.guards.core.GuardProfileException;
import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.layers.LockedReadRefreshProbe;
import ai.kumbuka.guards.statics.layers.PackageStructureProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A probe runs only on a profile it can trust: a departure without its reason
 * is refused before any probe runs, and a setting the probe does not read is
 * refused by the probe instead of leaving it on its default.
 */
class ProfileRefusalTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/profiles/";

    @Test
    void a_departure_without_its_reason_is_refused_loud() {
        assertThatThrownBy(() -> ProbeRunner.run(PackageStructureProbe.class, PROFILES + "unreasoned.yaml"))
            .isInstanceOf(GuardProfileException.class)
            .hasMessageContaining("exceptions[0].reason: the exception from PackageStructureProbe for helpers has "
                + "no reason; a departure is declared with its written reason");
    }

    @Test
    void a_setting_the_probe_does_not_read_is_refused_loud() {
        ProbeOutcome outcome = ProbeRunner.run(LockedReadRefreshProbe.class, PROFILES + "misspelt-setting.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("settings.LockedReadRefreshProbe of the guard profile of fixture sets [refreshCall], which "
                + "LockedReadRefreshProbe does not read; it reads [minimumLocking, refreshCalls]");
    }
}
