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

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The image, the environment and the audience come from the profile, and nothing else. */
class ServiceSettingsTest {

    @Test
    void reads_the_image_the_environment_and_the_audience() {
        ServiceSettings settings = ServiceSettings.of(profile(Map.of(
            "Image", Map.of("name", "kumbuka-notes:probe", "dockerfile", "src/main/docker/Dockerfile",
                "context", "target/quarkus-app"),
            "Environment", Map.of("NOTES_DB_JDBC_URL", "{database.jdbc-url}", "NOTES_TENANT_ID", "{tenant.a}"))));

        assertThat(settings.image()).isEqualTo("kumbuka-notes:probe");
        assertThat(settings.dockerfile()).contains(Path.of("src/main/docker/Dockerfile"));
        assertThat(settings.context()).contains(Path.of("target/quarkus-app"));
        assertThat(settings.environment()).containsEntry("NOTES_TENANT_ID", "{tenant.a}");
        assertThat(settings.audience()).as("the default audience").isEqualTo("kumbuka-notes");
        assertThat(settings.writerRoles()).as("no role by default").isEmpty();
    }

    @Test
    void reads_the_roles_the_writers_hold_and_refuses_one_that_is_no_name() {
        ServiceSettings settings = ServiceSettings.of(profile(Map.of("Image", Map.of("name", "kumbuka-notes:probe"),
            "Identity", Map.of("writerRoles", "owner, notes-reader"))));
        assertThat(settings.writerRoles()).containsExactly("owner", "notes-reader");

        assertThatThrownBy(() -> ServiceSettings.of(profile(Map.of("Image", Map.of("name", "kumbuka-notes:probe"),
                "Identity", Map.of("writerRoles", "owner; admin")))))
            .hasMessageContaining("settings.Identity.writerRoles names 'owner; admin', which is no role name");
    }

    @Test
    void reads_the_roles_the_reader_holds_apart_from_the_writers_and_refuses_one_that_is_no_name() {
        ServiceSettings settings = ServiceSettings.of(profile(Map.of("Image", Map.of("name", "kumbuka-notes:probe"),
            "Identity", Map.of("writerRoles", "owner", "readerRoles", "notes-reader"))));
        assertThat(settings.writerRoles()).containsExactly("owner");
        assertThat(settings.readerRoles()).containsExactly("notes-reader");
        assertThat(ServiceSettings.of(profile(Map.of("Image", Map.of("name", "kumbuka-notes:probe")))).readerRoles())
            .as("no role by default").isEmpty();

        assertThatThrownBy(() -> ServiceSettings.of(profile(Map.of("Image", Map.of("name", "kumbuka-notes:probe"),
                "Identity", Map.of("readerRoles", "reader/x")))))
            .hasMessageContaining("settings.Identity.readerRoles names 'reader/x', which is no role name");
        assertThatThrownBy(() -> ServiceSettings.of(profile(Map.of("Image", Map.of("name", "kumbuka-notes:probe"),
                "Identity", Map.of("readRoles", "reader")))))
            .hasMessageContaining("settings.Identity of the guard profile of notes sets [readRoles], which Identity "
                + "does not read");
    }

    @Test
    void takes_the_dockerfile_s_directory_as_the_context_and_an_audience_that_is_set() {
        ServiceSettings settings = ServiceSettings.of(profile(Map.of(
            "Image", Map.of("name", "registry.example:5000/kumbuka/notes:1.2.3", "dockerfile", "docker/Dockerfile"),
            "Identity", Map.of("audience", "https://platform.example/mcp"))));

        assertThat(settings.context()).contains(Path.of("docker").toAbsolutePath());
        assertThat(settings.audience()).isEqualTo("https://platform.example/mcp");
    }

    @Test
    void fails_loud_without_an_image() {
        assertThatThrownBy(() -> ServiceSettings.of(profile(Map.of())))
            .hasMessageContaining("settings.Image.name is required: a black-box probe starts the image the profile "
                + "names and no other");
    }

    @Test
    void refuses_an_image_without_a_fixed_tag() {
        assertThatThrownBy(() -> ServiceSettings.of(profile(Map.of("Image", Map.of("name", "kumbuka-notes")))))
            .hasMessageContaining("is no image name with a tag");
        assertThatThrownBy(() -> ServiceSettings.of(profile(Map.of("Image", Map.of("name", "kumbuka-notes:latest")))))
            .hasMessageContaining("the tag latest names no fixed image");
    }

    @Test
    void refuses_an_unknown_key_a_foreign_placeholder_and_a_variable_out_of_form() {
        assertThatThrownBy(() -> ServiceSettings.of(profile(Map.of("Image",
                Map.of("name", "kumbuka-notes:probe", "tag", "x")))))
            .hasMessageContaining("settings.Image of the guard profile of notes sets [tag], which Image does not read");
        assertThatThrownBy(() -> ServiceSettings.of(profile(Map.of("Image", Map.of("name", "kumbuka-notes:probe"),
                "Environment", Map.of("NOTES_DB_URL", "{database.url}")))))
            .hasMessageContaining("settings.Environment.NOTES_DB_URL uses the placeholder {database.url}, which the kit "
                + "does not know");
        assertThatThrownBy(() -> ServiceSettings.of(profile(Map.of("Image", Map.of("name", "kumbuka-notes:probe"),
                "Environment", Map.of("notes.db.url", "x")))))
            .hasMessageContaining("settings.Environment.notes.db.url is no environment variable");
        assertThatThrownBy(() -> ServiceSettings.of(profile(Map.of("Image",
                Map.of("name", "kumbuka-notes:probe", "context", "target")))))
            .hasMessageContaining("settings.Image.context is set without settings.Image.dockerfile");
    }

    private static GuardProfile profile(Map<String, Map<String, String>> settings) {
        return new GuardProfile(ProfileKind.SERVICE, "notes", "ai.kumbuka.notes", List.of(), new LinkedHashMap<>(settings));
    }
}
