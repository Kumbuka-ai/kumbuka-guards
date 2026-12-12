/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * The containers of a black-box probe, defined here and started by
 * {@link Environments}: PostgreSQL 16 and Keycloak in one Testcontainers
 * network with the service under test, which reaches them by their network
 * aliases.
 *
 * <p>The definitions are built without Docker, so that the tests of the kit
 * check them where no Docker runs.
 */
public final class KitContainers {

    /** The database image, the one the services' integration tests run against (C22.3). */
    public static final String POSTGRES_IMAGE = "postgres:16";

    /** The identity provider image, the version the services' realm tests use. */
    public static final String KEYCLOAK_IMAGE = "quay.io/keycloak/keycloak:26.0";

    /** The network alias of the shared database. */
    public static final String DATABASE_ALIAS = "database";

    /** The network alias of Keycloak; the issuer of every token names it. */
    public static final String KEYCLOAK_ALIAS = "keycloak";

    /** The port of the service under test inside its container (C24.1). */
    public static final int SERVICE_PORT = 8080;

    private KitContainers() {
    }

    /** The database in {@code network} under {@code alias}, not started. */
    public static PostgreSQLContainer postgres(Network network, String alias) {
        return new PostgreSQLContainer(DockerImageName.parse(POSTGRES_IMAGE))
            .withNetwork(network)
            .withNetworkAliases(alias);
    }

    /**
     * Keycloak in {@code network}, with both realms of the kit, {@code audience}
     * in every token, {@code writerRoles} held by the writers and
     * {@code readerRoles} by the reader, not started.
     *
     * <p>The hostname is fixed to the network alias, so that a token the probe
     * requests through the mapped port carries the issuer the service, inside
     * the network, is configured with.
     */
    public static GenericContainer<?> keycloak(Network network, String audience, List<String> writerRoles,
                                               List<String> readerRoles) {
        GenericContainer<?> keycloak = new GenericContainer<>(DockerImageName.parse(KEYCLOAK_IMAGE))
            .withNetwork(network)
            .withNetworkAliases(KEYCLOAK_ALIAS)
            .withExposedPorts(8080)
            .withEnv("KC_BOOTSTRAP_ADMIN_USERNAME", "admin")
            .withEnv("KC_BOOTSTRAP_ADMIN_PASSWORD", KitRealm.PASSWORD)
            .withEnv("KC_HOSTNAME", issuerBase())
            .withEnv("KC_HOSTNAME_BACKCHANNEL_DYNAMIC", "true")
            .withCommand("start-dev", "--import-realm")
            .waitingFor(Wait.forHttp("/realms/" + KitRealm.OTHER_REALM + "/.well-known/openid-configuration")
                .forPort(8080).withStartupTimeout(Duration.ofMinutes(4)));
        for (String realm : KitRealm.RESOURCES) {
            keycloak.withCopyToContainer(Transferable.of(KitRealm.render(realm, audience, writerRoles, readerRoles)),
                "/opt/keycloak/data/import/" + realm);
        }
        return keycloak;
    }

    /** The base of every issuer, as the service inside the network reaches Keycloak. */
    public static String issuerBase() {
        return "http://" + KEYCLOAK_ALIAS + ":8080";
    }

    /** The issuer of {@code realm} inside the network. */
    public static String issuer(String realm) {
        return issuerBase() + "/realms/" + realm;
    }

    /**
     * The service under test from {@code image}, in {@code network} under
     * {@code alias}, with {@code environment}, ready when its readiness
     * answers 200; not started.
     */
    public static GenericContainer<?> service(String image, Network network, String alias,
                                              Map<String, String> environment) {
        return new GenericContainer<>(DockerImageName.parse(image))
            .withNetwork(network)
            .withNetworkAliases(alias)
            .withEnv(environment)
            .withExposedPorts(SERVICE_PORT)
            .waitingFor(new ReadyOrExited(Duration.ofMinutes(3)));
    }
}
