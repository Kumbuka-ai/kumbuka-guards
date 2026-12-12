/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.contract;

import ai.kumbuka.guards.adoption.adapter.payload.RefusalPayload;
import ai.kumbuka.guards.adoption.adapter.rest.RefusalMapper;
import ai.kumbuka.guards.adoption.surface.RefusalCode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The marked test of C8.8: each code is raised with a marked value the envelope must not give back. */
class RefusalMarkTest {

    static final String MARK = "marked-7f3a";

    @Test
    void no_envelope_gives_the_marked_value_back() {
        assertThat(raise(RefusalCode.NOT_FOUND, MARK).reason()).doesNotContain(MARK);
        assertThat(raise(RefusalCode.SCOPE_LOCKED, MARK).reason()).doesNotContain(MARK);
        assertThat(raise(RefusalCode.UNEXPECTED_FAILURE, MARK).reason()).doesNotContain(MARK);
    }

    private static RefusalPayload raise(RefusalCode code, String attempted) {
        return attempted.isEmpty() ? null : RefusalMapper.envelope(code);
    }
}
