/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes.wire;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.ProfileKind;
import ai.kumbuka.guards.probes.ProbeFixtures;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link NullIsAbsentProbe} against a service whose answer holds, where the
 * other answer holds JSON {@code null} or the unique value of its call, a
 * text that reads like what the probe writes for them: the text {@code null},
 * the text {@code <unique>}. Neither is null nor the unique value, so both
 * answer apart and are reported (C7.4).
 */
class NullIsAbsentMarkerTest {

    private static final GuardProfile PROFILE =
        new GuardProfile(ProfileKind.SERVICE, "stub", "ai.kumbuka.stub", List.of(), Map.of());

    @Test
    void a_member_that_is_null_in_one_answer_and_the_text_null_in_the_other_is_reported() throws Exception {
        try (NotesStub stub = new NotesStub(NotesStub.Defect.NULL_BODY_SHOWN, NotesStub.Defect.NULL_BODY_KEPT)) {
            assertThatThrownBy(() -> new NullIsAbsentProbe().null_and_absence_answer_alike_on_both_surfaces(PROFILE,
                stub.service(ProbeFixtures.load("fixtures/notes-assigned.yaml"))))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("MCP create with [fields.body] sent as null: answered {fields={title=probe "
                    + "<unique>, body=null}} where the call that leaves it out answered {fields={title=probe "
                    + "<unique>, body=<null>}}")
                .hasMessageNotContaining("MCP update")
                .hasMessageNotContaining("REST update");
        }
    }

    @Test
    void a_member_that_holds_the_unique_value_in_one_answer_and_the_text_unique_in_the_other_is_reported()
            throws Exception {
        try (NotesStub stub = new NotesStub(NotesStub.Defect.TITLE_UNIQUE_SPELLED)) {
            assertThatThrownBy(() -> new NullIsAbsentProbe().null_and_absence_answer_alike_on_both_surfaces(PROFILE,
                stub.service(ProbeFixtures.load("fixtures/notes-assigned.yaml"))))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("MCP create with [fields.body] sent as null: answered {fields={title=\"probe "
                    + "<unique>\"}} where the call that leaves it out answered {fields={title=probe <unique>}}")
                .hasMessageNotContaining("MCP update")
                .hasMessageNotContaining("REST update");
        }
    }
}
