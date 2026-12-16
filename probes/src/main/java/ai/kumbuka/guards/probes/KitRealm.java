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
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * The identities of the kit: two Keycloak realms, one per tenant, that the
 * Keycloak of a black-box probe imports.
 *
 * <p>The first realm, {@value #REALM}, is the tenant the service under test is
 * bound to; it holds the writer, a second writer, a reader whom the fixture
 * grants reading alone, and an identity without any role. The second realm, {@value #OTHER_REALM}, is another tenant
 * with one
 * member. Every user has a fixed id, which is the {@code sub} of its tokens, so
 * the SQL file of a service's probe fixture can grant it rights by name
 * ({@code {subject.writer}} and the like, see {@link Placeholders}). The realms
 * carry no role of any service, unless the profile names the roles the writers
 * and the reader hold, for a service that reads permissions from the token;
 * the identity without a role never holds one. Every access token carries
 * the alias of its realm's tenant as the claim {@code organization}
 * ({@link #ORGANIZATION_A}, {@link #ORGANIZATION_B}), for a composing build that
 * resolves the tenant from that claim alone.
 *
 * <p>The credentials below are test credentials of the kit's realms and of
 * nothing else; the realms are imported into a container that lives as long as
 * the test run.
 */
public final class KitRealm {

    /** The realm of the tenant the service under test is bound to. */
    public static final String REALM = "kumbuka-probe";

    /** The realm of another tenant. */
    public static final String OTHER_REALM = "kumbuka-probe-other";

    /** The client every token is requested through, by direct grant. */
    public static final String CLIENT = "kumbuka-probe";

    /** The secret of {@link #CLIENT}: a test credential of the kit realm. */
    public static final String CLIENT_SECRET = "kit-test-only-not-a-secret";

    /** The password of every user of both realms: a test credential of the kit realm. */
    public static final String PASSWORD = "kit-test-only-password";

    /** The tenant of {@link #REALM}, which the service under test is bound to. */
    public static final String TENANT_A = "5f3c1a9e-8b7d-4c6e-a2f4-0e9d8c7b6a51";

    /** The tenant of {@link #OTHER_REALM}. */
    public static final String TENANT_B = "0c2e4a6c-9d8b-4f7a-b6e5-1d3c5b7a9f82";

    /**
     * The alias of the tenant of {@link #REALM}, which every access token of
     * that realm carries as the string claim {@code organization}. It is a
     * routing name of the kit realms, not a tenant: it points to
     * {@link #TENANT_A} once the probe fixture of a composing build, which resolves
     * the tenant from that claim, lays down the mapping.
     */
    public static final String ORGANIZATION_A = "kumbuka-probe-a";

    /**
     * The alias of the tenant of {@link #OTHER_REALM}, which every access token
     * of that realm carries as the string claim {@code organization}. It is a
     * routing name of the kit realms, not a tenant: it points to
     * {@link #TENANT_B} once the probe fixture of a composing build, which resolves
     * the tenant from that claim, lays down the mapping.
     */
    public static final String ORGANIZATION_B = "kumbuka-probe-b";

    /** The resources of the two realms, with {@value #AUDIENCE} where the service's audience goes. */
    static final List<String> RESOURCES = List.of("kit-realm.json", "kit-realm-other.json");

    static final String AUDIENCE = "@AUDIENCE@";

    private static final ObjectMapper JSON = new ObjectMapper();

    /** The users of the two realms. */
    public enum Identity {

        /** The caller every probe writes and reads as: the fixture grants it the visible scope. */
        WRITER("probe-writer", "7b9d2c4e-1a3f-4e5b-8c6d-0f1e2d3c4b5a", REALM),

        /** A second caller of the same tenant: the fixture grants it the visible scope as well. */
        SECOND("probe-second", "2c8e4a6b-3d5f-4a7c-9e1b-6d4c2b0a8f7e", REALM),

        /** A caller of the same tenant whom the fixture grants reading the visible scope, and nothing else. */
        READER("probe-reader", "5d7f9b1c-3e5a-4c7e-9f2b-8a6c4e2d0b3f", REALM),

        /** A valid token of the tenant with no role, which the fixture grants nothing. */
        ROLELESS("probe-roleless", "9e1d3b5f-7a2c-4e6b-8d0f-1a3c5e7b9d2f", REALM),

        /** A member of the other tenant. */
        OTHER("probe-other", "4a6c8e0b-2d4f-4b6a-8c0e-3f5b7d9a1c4e", OTHER_REALM);

        private final String username;
        private final String subject;
        private final String realm;

        Identity(String username, String subject, String realm) {
            this.username = username;
            this.subject = subject;
            this.realm = realm;
        }

        public String username() {
            return username;
        }

        /** The {@code sub} of the identity's tokens. */
        public String subject() {
            return subject;
        }

        public String realm() {
            return realm;
        }
    }

    private KitRealm() {
    }

    /** The realm file {@code resource}, with {@code audience} as the audience its tokens carry. */
    public static String render(String resource, String audience) {
        return render(resource, audience, List.of(), List.of());
    }

    /** The realm file {@code resource} with the roles of the writers and none for the reader. */
    public static String render(String resource, String audience, List<String> writerRoles) {
        return render(resource, audience, writerRoles, List.of());
    }

    /**
     * The realm file {@code resource}, with {@code audience} as the audience its
     * tokens carry, and {@code writerRoles} as realm roles every user but the reader and the
     * identity without a role holds: for a service that still reads a
     * caller's permissions from the roles of the token rather than from the
     * security resolver (C15.3), the roles its profile names under
     * {@code settings.Identity.writerRoles}. The reader holds
     * {@code readerRoles} instead, the roles of {@code settings.Identity.readerRoles}.
     */
    public static String render(String resource, String audience, List<String> writerRoles,
                                List<String> readerRoles) {
        if (!RESOURCES.contains(resource)) {
            throw new IllegalArgumentException("no realm of the kit is named " + resource);
        }
        if (audience == null || audience.isBlank() || audience.contains("\"") || audience.contains("\\")) {
            throw new IllegalArgumentException("the audience must be a plain text, not '" + audience + "'");
        }
        String text;
        try (InputStream in = KitRealm.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("the realm " + resource + " is not beside " + KitRealm.class.getName());
            }
            text = new String(in.readAllBytes(), StandardCharsets.UTF_8).replace(AUDIENCE, audience);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (writerRoles.isEmpty() && readerRoles.isEmpty()) {
            return text;
        }
        try {
            ObjectNode realm = (ObjectNode) JSON.readTree(text);
            ArrayNode roles = realm.withObject("roles").withArray("realm");
            for (String role : writerRoles) {
                roles.addObject().put("name", role).put("description", "A role the profile names for the writers.");
            }
            for (String role : readerRoles) {
                if (!writerRoles.contains(role)) {
                    roles.addObject().put("name", role).put("description", "A role the profile names for the reader.");
                }
            }
            for (JsonNode user : realm.withArray("users")) {
                String username = user.get("username").asText();
                ArrayNode held = ((ObjectNode) user).withArray("realmRoles");
                if (Identity.READER.username().equals(username)) {
                    readerRoles.forEach(held::add);
                } else if (!Identity.ROLELESS.username().equals(username)) {
                    writerRoles.forEach(held::add);
                }
            }
            return JSON.writerWithDefaultPrettyPrinter().writeValueAsString(realm);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
