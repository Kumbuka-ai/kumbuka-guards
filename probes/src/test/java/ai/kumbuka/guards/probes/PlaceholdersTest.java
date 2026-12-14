/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The placeholders of an environment value and an SQL file resolve to what the probe knows, and to nothing else. */
class PlaceholdersTest {

    @Test
    void resolves_every_placeholder_of_a_text() {
        Placeholders placeholders = Placeholders.of(values());

        assertThat(placeholders.resolve("x", "{database.jdbc-url}?user={database.username}"))
            .isEqualTo("jdbc:postgresql://database:5432/probe_1?user=test");
        assertThat(placeholders.resolve("x", "'{tenant.a}', '{subject.writer}'"))
            .isEqualTo("'" + KitRealm.TENANT_A + "', '" + KitRealm.Identity.WRITER.subject() + "'");
        assertThat(placeholders.resolve("x", "('{organization.a}', '{tenant.a}')"))
            .isEqualTo("('kumbuka-probe-a', '" + KitRealm.TENANT_A + "')");
        assertThat(placeholders.resolve("x", "no placeholder, {not one}")).isEqualTo("no placeholder, {not one}");
    }

    @Test
    void refuses_a_placeholder_the_kit_does_not_know_naming_where_it_stands() {
        assertThatThrownBy(() -> Placeholders.of(values()).resolve("probe/directory.sql", "{tenant.c}"))
            .hasMessageStartingWith("probe/directory.sql uses the placeholder {tenant.c}, which the kit does not know");
    }

    @Test
    void needs_a_value_for_every_placeholder() {
        Map<String, String> partial = values();
        partial.remove("oidc.issuer");
        assertThatThrownBy(() -> Placeholders.of(partial)).hasMessage("no value for the placeholders [oidc.issuer]");
    }

    @Test
    void needs_a_value_for_each_organization_alias() {
        Map<String, String> partial = values();
        partial.remove("organization.a");
        partial.remove("organization.b");
        assertThatThrownBy(() -> Placeholders.of(partial))
            .hasMessage("no value for the placeholders [organization.a, organization.b]");
    }

    @Test
    void names_the_two_tenants_their_aliases_and_the_five_subjects_of_the_kit_realm() {
        assertThat(Placeholders.ENVIRONMENT).contains("organization.a", "organization.b");
        assertThat(Placeholders.realm()).containsOnlyKeys("tenant.a", "tenant.b", "organization.a", "organization.b",
            "subject.writer", "subject.second", "subject.reader", "subject.roleless", "subject.other");
        assertThat(Placeholders.realm().get("subject.reader")).isEqualTo(KitRealm.Identity.READER.subject());
        assertThat(Placeholders.realm().get("tenant.a")).isNotEqualTo(Placeholders.realm().get("tenant.b"));
        assertThat(Placeholders.realm()).containsEntry("organization.a", "kumbuka-probe-a")
            .containsEntry("organization.b", "kumbuka-probe-b");
        assertThat(Placeholders.realm().get("organization.a")).isNotEqualTo(Placeholders.realm().get("organization.b"));
    }

    private static Map<String, String> values() {
        Map<String, String> values = new LinkedHashMap<>(Placeholders.realm());
        values.put("database.jdbc-url", "jdbc:postgresql://database:5432/probe_1");
        values.put("database.host", "database");
        values.put("database.port", "5432");
        values.put("database.name", "probe_1");
        values.put("database.username", "test");
        values.put("database.password", "test");
        values.put("oidc.issuer", "http://keycloak:8080/realms/kumbuka-probe");
        values.put("oidc.audience", "kumbuka-notes");
        return values;
    }
}
