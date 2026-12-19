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
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link NullIsAbsentProbe} against a service whose objects carry an instant
 * of their own beyond {@code created_at} and {@code updated_at}, here
 * {@code changed_at}: an instant says when an object was written and is no
 * semantics of null (C7.4), so a member on {@code _at} whose value is an
 * instant after RFC 3339 in both answers is left out of the comparison. A
 * member on {@code _at} whose value is a text that is no instant is still
 * compared, also where that text reads {@code <instant>}.
 */
class NullIsAbsentInstantTest {

    private static final GuardProfile PROFILE =
        new GuardProfile(ProfileKind.SERVICE, "stub", "ai.kumbuka.stub", List.of(), Map.of());

    @Test
    void a_member_on_at_that_holds_an_instant_in_both_answers_is_left_out_of_the_comparison() throws Exception {
        try (NotesStub stub = new NotesStub(Set.of(NotesStub.Stamp.CHANGED_AT))) {
            assertThatCode(() -> new NullIsAbsentProbe().null_and_absence_answer_alike_on_both_surfaces(PROFILE,
                stub.service(ProbeFixtures.load("fixtures/notes-assigned.yaml")))).doesNotThrowAnyException();
        }
    }

    @Test
    void a_member_on_at_that_holds_a_text_is_still_compared() throws Exception {
        try (NotesStub stub = new NotesStub(Set.of(NotesStub.Stamp.SOMETHING_AT_TEXT))) {
            assertThatThrownBy(() -> new NullIsAbsentProbe().null_and_absence_answer_alike_on_both_surfaces(PROFILE,
                stub.service(ProbeFixtures.load("fixtures/notes-assigned.yaml"))))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("MCP create with [fields.body] sent as null: answered {something_at=write 2, "
                    + "fields={title=probe <unique>}} where the call that leaves it out answered {something_at=write 1, "
                    + "fields={title=probe <unique>}}");
        }
    }

    @Test
    void a_member_on_at_that_holds_an_instant_against_the_text_instant_is_still_compared() throws Exception {
        try (NotesStub stub = new NotesStub(Set.of(NotesStub.Stamp.CHANGED_AT_INSTANT_OR_TEXT))) {
            assertThatThrownBy(() -> new NullIsAbsentProbe().null_and_absence_answer_alike_on_both_surfaces(PROFILE,
                stub.service(ProbeFixtures.load("fixtures/notes-assigned.yaml"))))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("MCP create with [fields.body] sent as null: answered {changed_at=<instant>, "
                    + "fields={title=probe <unique>}} where the call that leaves it out answered "
                    + "{changed_at=<instant 2026-12-19T08:00:00Z>, fields={title=probe <unique>}}")
                .hasMessageContaining("MCP update with fields.title sent as null")
                .hasMessageContaining("REST update with fields.title sent as null");
        }
    }
}
