/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.toolschema;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.declaration.ToolSchemaProjectionProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link ToolSchemaProjectionProbe}: red against an enumeration that leaves a declared value out and adds one, an enumeration under fields that leaves one out, an argument the tool schema does not carry and a call without a tool, green against complete enumerations and an argument left open, and red against a declared departure, which the probe admits none of.
 */
class ToolSchemaProjectionRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/toolschema/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(ToolSchemaProjectionProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("ToolSchemaProjectionProbe (C4.7) against fixture: every tool schema that enumerates an argument's values enumerates exactly the values the declaration declares for it")
            .contains("  - fixture_query sort: enumerates [id, created_at, title] and leaves out the declared [rank]")
            .contains("  - fixture_query sort: enumerates [id, created_at, title], which names [title] the declaration does not declare")
            .contains("  - fixture_query fields.part: enumerates [dispatch] and leaves out the declared [return]")
            .contains("  - fixture_query direction: declares [asc, desc] and is absent from the tool schema")
            .contains("  - fixture_read mode: declares [full] and the call has no tool")
            .doesNotContain("fixture_query kinds");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(ToolSchemaProjectionProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_admits_no_declared_departure_and_says_so() {
        ProbeOutcome outcome = ProbeRunner.run(ToolSchemaProjectionProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("ToolSchemaProjectionProbe admits no declared departure");
    }
}
