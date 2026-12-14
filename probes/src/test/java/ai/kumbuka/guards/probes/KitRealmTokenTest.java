/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The tokens Keycloak issues from the kit realms, as imported into the
 * container a black-box probe starts: an access token of the first realm
 * carries the string claim {@code organization} with the alias of its tenant,
 * one of the second realm the alias of the other tenant. The aliases are
 * written here, not read from {@link KitRealm}.
 *
 * <p>Where no Docker is reachable the test stands down with its named
 * condition; the CI of the kit has Docker.
 */
@Testcontainers(disabledWithoutDocker = true)
class KitRealmTokenTest {

    private static Network network;
    private static GenericContainer<?> keycloak;
    private static Tokens tokens;

    @BeforeAll
    static void start() {
        network = Network.newNetwork();
        keycloak = KitContainers.keycloak(network, "kumbuka-notes", List.of(), List.of());
        keycloak.start();
        tokens = new Tokens("http://" + keycloak.getHost() + ":" + keycloak.getMappedPort(8080));
    }

    @AfterAll
    static void stop() {
        if (keycloak != null) {
            keycloak.stop();
        }
        if (network != null) {
            network.close();
        }
    }

    @Test
    void an_access_token_of_the_first_realm_carries_the_alias_of_its_tenant() {
        assertThat(Tokens.claim(tokens.of(KitRealm.Identity.WRITER), "organization")).isEqualTo("kumbuka-probe-a");
    }

    @Test
    void an_access_token_of_the_second_realm_carries_the_alias_of_the_other_tenant() {
        assertThat(Tokens.claim(tokens.of(KitRealm.Identity.OTHER), "organization")).isEqualTo("kumbuka-probe-b");
    }
}
