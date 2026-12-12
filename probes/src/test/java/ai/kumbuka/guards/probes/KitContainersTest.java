/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The containers of a black-box probe, as defined before anything starts: one
 * network, PostgreSQL 16, Keycloak in the services' version with the issuer
 * fixed to its alias, and the service on port 8080 with the profile's
 * environment. Read without Docker.
 */
class KitContainersTest {

    private final Network network = Network.newNetwork();

    @Test
    void the_database_is_postgres_16_in_the_network_under_its_alias() {
        PostgreSQLContainer postgres = KitContainers.postgres(network, "database");

        assertThat(image(postgres)).isEqualTo("postgres:16");
        assertThat(postgres.getNetwork()).isSameAs(network);
        assertThat(postgres.getNetworkAliases()).contains("database");
    }

    @Test
    void keycloak_imports_both_realms_and_names_one_issuer_inside_and_outside_the_network() {
        GenericContainer<?> keycloak = KitContainers.keycloak(network, "kumbuka-notes", List.of("owner"),
            List.of("notes-reader"));

        assertThat(image(keycloak)).isEqualTo("quay.io/keycloak/keycloak:26.0");
        assertThat(keycloak.getNetwork()).isSameAs(network);
        assertThat(keycloak.getNetworkAliases()).contains("keycloak");
        assertThat(keycloak.getCommandParts()).containsExactly("start-dev", "--import-realm");
        assertThat(keycloak.getEnvMap()).containsEntry("KC_HOSTNAME", "http://keycloak:8080");
        assertThat(KitContainers.issuer(KitRealm.REALM)).isEqualTo("http://keycloak:8080/realms/kumbuka-probe");
    }

    @Test
    void the_service_runs_the_image_with_the_environment_on_port_8080() {
        GenericContainer<?> service = KitContainers.service("kumbuka-notes:probe", network, "service-1",
            Map.of("NOTES_TENANT_ID", KitRealm.TENANT_A));

        assertThat(image(service)).isEqualTo("kumbuka-notes:probe");
        assertThat(service.getNetworkAliases()).contains("service-1");
        assertThat(service.getEnvMap()).containsEntry("NOTES_TENANT_ID", KitRealm.TENANT_A);
        assertThat(service.getExposedPorts()).containsExactly(8080);
    }

    /** The image a definition names, read without asking Docker to resolve it. */
    private static String image(GenericContainer<?> container) {
        Matcher m = Pattern.compile("imageName=([^,)]+)").matcher(String.valueOf(container.getImage()));
        assertThat(m.find()).as("the definition names its image: %s", container.getImage()).isTrue();
        return m.group(1);
    }
}
