/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.harness;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A stand-in probe for the harness tests: passes for the service "alpha" and
 * fails, naming the service it saw, for any other. Not matched by Surefire's
 * test name patterns, so it runs only through the harness.
 */
@ExtendWith(GuardProfileExtension.class)
class ServiceNameProbe {

    @Test
    void the_service_is_alpha(GuardProfile profile) {
        assertThat(profile.service()).as("the service of the profile").isEqualTo("alpha");
    }
}
