/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.wire.AnswerShapeConformanceProbe;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * {@link AnswerShapeConformanceProbe} against the fixture service: red against a page with a member beside objects and next_cursor
 * ({@code FIXTURE_DEFECT=answer-shape}), green against the sound service, and red
 * where the profile declares a departure. Needs Docker; stands down without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class AnswerShapeConformanceRedProofIT {

    @Test
    void red_against_answer_shape() {
        RedProof.red(AnswerShapeConformanceProbe.class, "profiles/answer-shape.yaml",
            "MCP list of two: carries [objects, next_cursor, total] where exactly objects and next_cursor are due (C9.2)",
            "(C9.2)");
    }

    @Test
    void green_against_the_sound_service() {
        RedProof.green(AnswerShapeConformanceProbe.class);
    }

    @Test
    void a_declared_departure_is_reported_for_it_admits_none() {
        RedProof.admitsNone(AnswerShapeConformanceProbe.class);
    }
}
