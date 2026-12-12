/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.ProfileKind;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** A probe reads the keys it names and refuses every other. */
class ProbeSettingsTest {

    private static GuardProfile profile(Map<String, String> values) {
        return new GuardProfile(ProfileKind.SERVICE, "kit", "ai.kumbuka.guards.statics", List.of(),
            Map.of("Probe", values));
    }

    @Test
    void reads_values_lists_and_numbers_with_their_defaults() {
        ProbeSettings settings = ProbeSettings.of(profile(Map.of("names", " a, b ,,c", "floor", "7")), "Probe",
            "names", "floor", "absent");

        assertThat(settings.list("names", List.of())).containsExactly("a", "b", "c");
        assertThat(settings.integer("floor", 0)).isEqualTo(7);
        assertThat(settings.string("absent", "fallback")).isEqualTo("fallback");
    }

    @Test
    void refuses_a_key_the_probe_does_not_read_and_a_missing_required_one() {
        assertThatThrownBy(() -> ProbeSettings.of(profile(Map.of("nmes", "a")), "Probe", "names"))
            .hasMessageContaining("settings.Probe of the guard profile of kit sets [nmes], which Probe does not read");
        assertThatThrownBy(() -> ProbeSettings.of(profile(Map.of()), "Probe", "floor").required("floor", "why"))
            .hasMessage("settings.Probe.floor is required: why. Set it in kumbuka-guards.yaml");
    }
}
