/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The loader of the probe fixture reads a sound fixture and refuses, naming the field, what it cannot trust. */
class ProbeFixturesTest {

    @Test
    void reads_every_role_with_its_two_surfaces() {
        ProbeFixture fixture = ProbeFixtures.load("fixtures/good.yaml");

        assertThat(fixture.scopes()).isEqualTo(new ProbeFixture.Scopes("probe-notes", "other-notes"));
        assertThat(fixture.addresses().invisible()).isEqualTo("notes://other-notes/note/1");
        assertThat(fixture.database().before()).containsExactly("fixtures/seed.sql");
        ProbeFixture.Call list = fixture.required(ProbeFixture.Role.LIST);
        assertThat(list.rest().method()).isEqualTo("GET");
        assertThat(list.rest().query()).isEqualTo(Map.of("kind", "note"));
        assertThat(list.rest().body()).isEmpty();
        assertThat(list.mcp().tool()).isEqualTo("notes_query");
        assertThat(fixture.call(ProbeFixture.Role.REMOVE)).as("remove is optional").isEmpty();
        assertThat(ProbeFixtures.load("fixtures/with-remove.yaml").call(ProbeFixture.Role.REMOVE)).isPresent();
    }

    @Test
    void renders_a_call_with_the_bindings_of_the_probe() {
        ProbeFixture fixture = ProbeFixtures.load("fixtures/good.yaml");
        Bindings bindings = new Bindings("probe-notes", "notes://probe-notes/note/7", "u1");

        assertThat(bindings.render(fixture.required(ProbeFixture.Role.UPDATE).rest().path()))
            .isEqualTo("/api/probe-notes/note/7");
        assertThat(bindings.render(fixture.required(ProbeFixture.Role.CREATE).mcp().arguments()))
            .isEqualTo(Map.of("scope", "probe-notes", "selector", "note", "fields", Map.of("title", "probe u1")));
    }

    @Test
    void refuses_an_unknown_key_at_any_level() {
        refused("fixtures/unknown-key.yaml", "probe fixture 'fixtures/unknown-key.yaml': scope: unknown key, expected one "
            + "of addresses, assigned, calls, database, scopes");
        refused("fixtures/unknown-rest-key.yaml", "calls.read.rest.header: unknown key, expected one of body, method, "
            + "path, query");
    }

    @Test
    void reads_the_locked_scope_and_the_grants_of_the_runtime_role() {
        ProbeFixture fixture = ProbeFixtures.load("fixtures/with-database.yaml");

        assertThat(fixture.scopes().locked()).contains("locked-notes");
        assertThat(fixture.database().grants()).containsOnlyKeys("notes.note", "platform.scope_access");
        assertThat(fixture.database().grants().get("notes.note")).containsExactlyInAnyOrder("SELECT", "INSERT",
            "UPDATE", "DELETE");
        assertThat(fixture.database().grants().get("platform.scope_access")).containsExactly("SELECT");
        ProbeFixture plain = ProbeFixtures.load("fixtures/good.yaml");
        assertThat(plain.scopes().locked()).as("optional").isEmpty();
        assertThat(plain.database().grants()).as("no grant named: the runtime role holds nothing").isEmpty();
    }

    @Test
    void refuses_a_grant_that_is_no_privilege_on_no_relation_and_a_scope_key_it_does_not_know() {
        refused("fixtures/bad-grant-privilege.yaml", "probe fixture 'fixtures/bad-grant-privilege.yaml': "
            + "database.grants.notes.note: 'WRITE' is not one of [SELECT, INSERT, UPDATE, DELETE, TRUNCATE, "
            + "REFERENCES, TRIGGER]");
        refused("fixtures/bad-grant-relation.yaml", "database.grants.note: 'note' is no relation; write it as "
            + "<schema>.<name> in lower case");
        refused("fixtures/unknown-scope-key.yaml", "scopes.archived: unknown key, expected one of invisible, locked, "
            + "visible");
    }

    @Test
    void reads_the_unrouted_depth_and_takes_one_where_it_is_not_named() {
        assertThat(ProbeFixtures.load("fixtures/good.yaml").addresses().unroutedDepth()).as("not named").isEqualTo(1);
        assertThat(ProbeFixtures.load("fixtures/unrouted-depth-2.yaml").addresses().unroutedDepth()).isEqualTo(2);
        assertThat(ProbeFixtures.load("fixtures/unrouted-depth-8.yaml").addresses().unroutedDepth()).isEqualTo(8);
        assertThat(new ProbeFixture.Addresses("notes://probe-notes/note/999", "notes://other-notes/note/1")
            .unroutedDepth()).as("the two-argument form").isEqualTo(1);
    }

    @Test
    void refuses_an_unrouted_depth_that_is_no_whole_number_from_one_to_eight() {
        for (String given : java.util.List.of("0", "9", "negative", "text", "fraction")) {
            String resource = "fixtures/unrouted-depth-" + given + ".yaml";
            refused(resource, "probe fixture '" + resource + "': addresses.unrouted_depth: ");
            refused(resource, "is no depth; write a whole number from 1 to 8");
        }
        refused("fixtures/unrouted-depth-text.yaml", "addresses.unrouted_depth: '\"2\"' is no depth");
        refused("fixtures/unrouted-depth-fraction.yaml", "addresses.unrouted_depth: '1.5' is no depth");
        refused("fixtures/unrouted-depth-negative.yaml", "addresses.unrouted_depth: '-1' is no depth");
    }

    @Test
    void refuses_an_unrouted_depth_named_as_null() {
        refusedDepth("fixtures/unrouted-depth-null.yaml", "null");
    }

    @Test
    void refuses_an_unrouted_depth_named_as_tilde() {
        refusedDepth("fixtures/unrouted-depth-tilde.yaml", "null");
    }

    @Test
    void refuses_an_unrouted_depth_named_as_boolean() {
        refusedDepth("fixtures/unrouted-depth-true.yaml", "true");
    }

    @Test
    void refuses_a_missing_role_or_field() {
        refused("fixtures/missing-read.yaml", "calls.read: required; the probes need the call that plays this role");
        refused("fixtures/missing-visible.yaml", "scopes.visible: required and must not be empty");
    }

    @Test
    void refuses_what_cannot_be_a_call() {
        refused("fixtures/bad-method.yaml", "calls.update.rest.method: 'FETCH' is not one of [DELETE, GET, PATCH, POST, "
            + "PUT]");
        refused("fixtures/bad-path.yaml", "calls.list.rest.path: 'api/{scope}/note' is no path");
        refused("fixtures/unknown-placeholder.yaml", "calls.create.mcp.arguments.selector uses the placeholder "
            + "{selector}, which the kit does not know");
        refused("fixtures/incomplete-address.yaml", "addresses.absent: 'probe-notes/note/999' is no complete address");
    }

    @Test
    void refuses_an_sql_file_it_cannot_find_and_a_fixture_that_is_absent() {
        refused("fixtures/missing-sql.yaml", "database.after[0]: 'fixtures/absent.sql' is not on the class path");
        refused("fixtures/absent.yaml", "probe fixture 'fixtures/absent.yaml': not found on the class path");
    }

    private static void refusedDepth(String resource, String given) {
        refused(resource, "probe fixture '" + resource + "': addresses.unrouted_depth: '" + given
            + "' is no depth; write a whole number from 1 to 8");
    }

    private static void refused(String resource, String message) {
        assertThatThrownBy(() -> ProbeFixtures.load(resource)).isInstanceOf(ProbeFixtureException.class)
            .hasMessageContaining(message);
    }
}
