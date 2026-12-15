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
import ai.kumbuka.guards.probes.ProbeFixtureException;
import ai.kumbuka.guards.probes.ProbeFixtures;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link NullIsAbsentProbe} against a service that assigns every object a
 * number of its own and answers it under {@code fields.number}, so that two
 * otherwise equal creates never answer alike (NotesStub). The members the
 * fixture names under {@code assigned} are left out of the comparison; without
 * them the probe behaves as before, a member it does not name is still
 * compared, and a path that names an argument of a call is refused.
 */
class NullIsAbsentAssignedTest {

    private static final GuardProfile PROFILE =
        new GuardProfile(ProfileKind.SERVICE, "stub", "ai.kumbuka.stub", List.of(), Map.of());

    @Test
    void a_member_the_fixture_names_as_assigned_is_left_out_of_the_comparison() throws Exception {
        try (NotesStub stub = new NotesStub()) {
            assertThatCode(() -> new NullIsAbsentProbe().null_and_absence_answer_alike_on_both_surfaces(PROFILE,
                stub.service(ProbeFixtures.load("fixtures/notes-assigned.yaml")))).doesNotThrowAnyException();
        }
    }

    @Test
    void without_a_named_member_the_probe_compares_the_assigned_number_as_before() throws Exception {
        try (NotesStub stub = new NotesStub()) {
            assertThatThrownBy(() -> new NullIsAbsentProbe().null_and_absence_answer_alike_on_both_surfaces(PROFILE,
                stub.service(ProbeFixtures.load("fixtures/notes.yaml"))))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("MCP create with [fields.body] sent as null: answered {fields={number=")
                .hasMessageContaining("MCP update with fields.title sent as null")
                .hasMessageContaining("REST update with fields.title sent as null");
        }
    }

    @Test
    void a_member_not_named_that_answers_apart_is_still_reported() throws Exception {
        try (NotesStub stub = new NotesStub(NotesStub.Defect.NULL_BODY_KEPT)) {
            assertThatThrownBy(() -> new NullIsAbsentProbe().null_and_absence_answer_alike_on_both_surfaces(PROFILE,
                stub.service(ProbeFixtures.load("fixtures/notes-assigned.yaml"))))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("MCP create with [fields.body] sent as null: answered {fields={title=probe "
                    + "<unique>, body=null}}")
                .hasMessageNotContaining("MCP update with fields.title sent as null")
                .hasMessageNotContaining("REST update");
        }
    }

    @Test
    void a_path_that_names_an_argument_of_a_call_is_refused() throws Exception {
        try (NotesStub stub = new NotesStub()) {
            assertThatThrownBy(() -> new NullIsAbsentProbe().null_and_absence_answer_alike_on_both_surfaces(PROFILE,
                stub.service(ProbeFixtures.load("fixtures/notes-assigned-argument.yaml"))))
                .isInstanceOf(ProbeFixtureException.class)
                .hasMessageContaining("assigned: fields.title names an argument of create_note");
        }
    }
}
