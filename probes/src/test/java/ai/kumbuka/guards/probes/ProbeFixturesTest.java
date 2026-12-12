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
            + "of addresses, calls, database, scopes");
        refused("fixtures/unknown-rest-key.yaml", "calls.read.rest.header: unknown key, expected one of body, method, "
            + "path, query");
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

    private static void refused(String resource, String message) {
        assertThatThrownBy(() -> ProbeFixtures.load(resource)).isInstanceOf(ProbeFixtureException.class)
            .hasMessageContaining(message);
    }
}
