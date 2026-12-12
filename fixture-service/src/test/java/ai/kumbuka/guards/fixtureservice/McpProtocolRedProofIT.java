/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.wire.McpProtocolProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link McpProtocolProbe} against the fixture service: red against an unknown tool answered with its name and without the accepted tools
 * ({@code FIXTURE_DEFECT=mcp-protocol}), green against the sound service, and red
 * where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class McpProtocolRedProofIT {

    @Test
    void red_against_mcp_protocol() {
        RedProof.red(McpProtocolProbe.class, "profiles/mcp-protocol.yaml",
            "tools/call of an unknown tool: repeats what arrived, zzprobe7781 (C4.3)",
            "tools/call");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(McpProtocolProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(McpProtocolProbe.class);
    }
}
