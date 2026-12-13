/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.harness;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

/**
 * A stand-in probe skipped as a whole, as the manifests skip a probe the
 * profile does not bind: none of its tests runs, and the harness must count
 * it as failed with the reason, not refuse it as a probe without a test.
 */
@Disabled("stands for a probe the profile does not bind")
class WholeDisabledProbe {

    @Test
    void never_runs() {
    }
}
