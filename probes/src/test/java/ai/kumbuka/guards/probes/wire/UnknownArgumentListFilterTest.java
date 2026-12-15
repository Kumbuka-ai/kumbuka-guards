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

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link UnknownArgumentProbe} against a service whose listing reads
 * {@code fields} as a filter, open by field name, and refuses a filter on a
 * field it does not know with its own refusal of a filter (NotesStub), not with
 * {@code ARGUMENT_UNKNOWN}. The case inside {@code fields} is not the listing's;
 * an undeclared member inside the {@code fields} of a create is still reported,
 * and so is an undeclared argument of the listing at its top level and in its
 * query.
 */
class UnknownArgumentListFilterTest {

    private static final GuardProfile PROFILE =
        new GuardProfile(ProfileKind.SERVICE, "stub", "ai.kumbuka.stub", List.of(), Map.of());

    @Test
    void the_fields_of_a_listing_are_a_filter_and_not_judged_as_a_record() throws Exception {
        try (NotesStub stub = new NotesStub()) {
            assertThatCode(() -> new UnknownArgumentProbe().every_call_refuses_an_undeclared_argument_on_both_surfaces(
                PROFILE, stub.service(ProbeFixtures.load("fixtures/notes.yaml")))).doesNotThrowAnyException();
        }
    }

    @Test
    void an_undeclared_member_inside_the_fields_of_a_create_is_still_reported() throws Exception {
        try (NotesStub stub = new NotesStub(NotesStub.Defect.CREATE_FIELDS_OPEN)) {
            assertThatThrownBy(() -> new UnknownArgumentProbe().every_call_refuses_an_undeclared_argument_on_both_surfaces(
                PROFILE, stub.service(ProbeFixtures.load("fixtures/notes.yaml"))))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("MCP create_note with an undeclared member inside fields: answered")
                .hasMessageContaining("REST note.create with an undeclared member inside the body's fields: answered")
                .hasMessageNotContaining("list_notes");
        }
    }

    @Test
    void an_undeclared_argument_of_a_listing_is_still_reported_at_the_top_level_and_in_the_query() throws Exception {
        try (NotesStub stub = new NotesStub(NotesStub.Defect.LIST_OPEN)) {
            assertThatThrownBy(() -> new UnknownArgumentProbe().every_call_refuses_an_undeclared_argument_on_both_surfaces(
                PROFILE, stub.service(ProbeFixtures.load("fixtures/notes.yaml"))))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("MCP list_notes with an undeclared argument at the top level: answered")
                .hasMessageContaining("REST note.list with an undeclared query parameter: answered")
                .hasMessageNotContaining("list_notes with an undeclared member inside fields");
        }
    }
}
