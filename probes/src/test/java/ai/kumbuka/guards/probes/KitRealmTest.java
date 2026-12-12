/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The realms of the kit: two tenants, fixed subjects, the service's audience, a direct grant. */
class KitRealmTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Test
    void the_first_realm_holds_the_writers_the_reader_and_the_identity_without_a_role() throws Exception {
        JsonNode realm = JSON.readTree(KitRealm.render("kit-realm.json", "kumbuka-notes"));

        assertThat(realm.get("realm").asText()).isEqualTo(KitRealm.REALM);
        assertThat(users(realm)).containsExactly(
            "probe-writer " + KitRealm.Identity.WRITER.subject() + " [member]",
            "probe-second " + KitRealm.Identity.SECOND.subject() + " [member]",
            "probe-roleless " + KitRealm.Identity.ROLELESS.subject() + " []",
            "probe-reader " + KitRealm.Identity.READER.subject() + " [member]");
    }

    @Test
    void the_second_realm_is_another_tenant() throws Exception {
        JsonNode realm = JSON.readTree(KitRealm.render("kit-realm-other.json", "kumbuka-notes"));

        assertThat(realm.get("realm").asText()).isEqualTo(KitRealm.OTHER_REALM);
        assertThat(users(realm)).containsExactly("probe-other " + KitRealm.Identity.OTHER.subject() + " [member]");
    }

    @Test
    void every_token_carries_the_audience_of_the_service_through_a_direct_grant() throws Exception {
        for (String resource : KitRealm.RESOURCES) {
            JsonNode client = JSON.readTree(KitRealm.render(resource, "kumbuka-notes")).get("clients").get(0);
            assertThat(client.get("clientId").asText()).isEqualTo(KitRealm.CLIENT);
            assertThat(client.get("secret").asText()).isEqualTo(KitRealm.CLIENT_SECRET);
            assertThat(client.get("directAccessGrantsEnabled").asBoolean()).isTrue();
            assertThat(client.get("protocolMappers").get(0).get("config").get("included.custom.audience").asText())
                .isEqualTo("kumbuka-notes");
            assertThat(KitRealm.render(resource, "kumbuka-notes")).doesNotContain(KitRealm.AUDIENCE);
        }
    }

    @Test
    void the_writer_roles_are_held_by_the_writers_and_the_reader_roles_by_the_reader() throws Exception {
        JsonNode realm = JSON.readTree(KitRealm.render("kit-realm.json", "kumbuka-notes",
            List.of("owner", "notes-editor"), List.of("notes-reader")));
        JsonNode other = JSON.readTree(KitRealm.render("kit-realm-other.json", "kumbuka-notes", List.of("owner")));

        assertThat(users(realm)).containsExactly(
            "probe-writer " + KitRealm.Identity.WRITER.subject() + " [member, owner, notes-editor]",
            "probe-second " + KitRealm.Identity.SECOND.subject() + " [member, owner, notes-editor]",
            "probe-roleless " + KitRealm.Identity.ROLELESS.subject() + " []",
            "probe-reader " + KitRealm.Identity.READER.subject() + " [member, notes-reader]");
        List<String> declared = new ArrayList<>();
        realm.get("roles").get("realm").forEach(role -> declared.add(role.get("name").asText()));
        assertThat(declared).containsExactly("member", "owner", "notes-editor", "notes-reader");
        assertThat(users(other)).containsExactly("probe-other " + KitRealm.Identity.OTHER.subject() + " [member, owner]");
    }

    @Test
    void refuses_an_audience_that_would_break_the_realm_and_a_realm_it_does_not_hold() {
        assertThatThrownBy(() -> KitRealm.render("kit-realm.json", "a\"b")).hasMessageContaining("plain text");
        assertThatThrownBy(() -> KitRealm.render("master.json", "x")).hasMessageContaining("no realm of the kit");
    }

    private static List<String> users(JsonNode realm) {
        List<String> users = new ArrayList<>();
        for (JsonNode user : realm.get("users")) {
            List<String> roles = new ArrayList<>();
            user.withArray("realmRoles").forEach(role -> roles.add(role.asText()));
            assertThat(user.get("credentials").get(0).get("value").asText()).isEqualTo(KitRealm.PASSWORD);
            users.add(user.get("username").asText() + " " + user.get("id").asText() + " " + roles);
        }
        return users;
    }
}
