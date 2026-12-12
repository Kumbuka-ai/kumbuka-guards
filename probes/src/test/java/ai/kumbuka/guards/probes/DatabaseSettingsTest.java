/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.ProfileKind;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * What the database probes read from the profile beside the catalogue: the
 * schemas, the binding variable, the tenant column, the history table, and the
 * roles a profile expects. Read without Docker.
 */
class DatabaseSettingsTest {

    @Test
    void defaults_to_the_service_s_schema_and_the_names_of_c19_4() {
        DatabaseSettings settings = DatabaseSettings.of(profile(Map.of()));

        assertThat(settings.schemas()).containsExactly("notes");
        assertThat(settings.binding()).isEqualTo("app.tenant_id");
        assertThat(settings.tenantColumn()).isEqualTo("tenant_id");
        assertThat(settings.history()).isEqualTo("flyway_schema_history");
        assertThat(settings.runtimeRole()).as("derived from the sessions").isEmpty();
        assertThat(settings.migratorRole()).as("derived from the history").isEmpty();
    }

    @Test
    void reads_every_key_it_knows() {
        DatabaseSettings settings = DatabaseSettings.of(profile(Map.of("schemas", "notes, notes_archive",
            "binding", "app.tenant", "tenantColumn", "tenant", "history", "schema_history",
            "runtimeRole", "kumbuka_notes", "migratorRole", "kumbuka_notes_migrator")));

        assertThat(settings.schemas()).containsExactly("notes", "notes_archive");
        assertThat(settings.binding()).isEqualTo("app.tenant");
        assertThat(settings.tenantColumn()).isEqualTo("tenant");
        assertThat(settings.history()).isEqualTo("schema_history");
        assertThat(settings.runtimeRole()).contains("kumbuka_notes");
        assertThat(settings.migratorRole()).contains("kumbuka_notes_migrator");
    }

    @Test
    void refuses_a_key_it_does_not_read_naming_the_section_and_the_field() {
        assertThatThrownBy(() -> DatabaseSettings.of(profile(Map.of("untenanted", "notes.cache"))))
            .hasMessageContaining("settings.Database of the guard profile of notes sets [untenanted], which Database "
                + "does not read");
    }

    @Test
    void refuses_a_name_that_is_no_identifier_and_a_binding_that_is_no_custom_variable() {
        assertThatThrownBy(() -> DatabaseSettings.of(profile(Map.of("schemas", "notes; drop"))))
            .hasMessageContaining("settings.Database.schemas names 'notes; drop', which is no plain identifier");
        assertThatThrownBy(() -> DatabaseSettings.of(profile(Map.of("tenantColumn", "Tenant"))))
            .hasMessageContaining("settings.Database.tenantColumn names 'Tenant'");
        assertThatThrownBy(() -> DatabaseSettings.of(profile(Map.of("runtimeRole", "kumbuka-notes"))))
            .hasMessageContaining("settings.Database.runtimeRole names 'kumbuka-notes'");
        assertThatThrownBy(() -> DatabaseSettings.of(profile(Map.of("binding", "tenant_id"))))
            .hasMessageContaining("settings.Database.binding is 'tenant_id', which is no custom session variable");
    }

    @Test
    void refuses_one_role_named_as_runtime_role_and_migrator() {
        assertThatThrownBy(() -> DatabaseSettings.of(profile(Map.of("runtimeRole", "kumbuka_notes",
                "migratorRole", "kumbuka_notes"))))
            .hasMessageContaining("names kumbuka_notes as the runtime role and as the migrator");
    }

    private static GuardProfile profile(Map<String, String> database) {
        Map<String, Map<String, String>> settings = new LinkedHashMap<>();
        if (!database.isEmpty()) {
            settings.put("Database", database);
        }
        return new GuardProfile(ProfileKind.SERVICE, "notes", "ai.kumbuka.notes", List.of(), settings);
    }
}
