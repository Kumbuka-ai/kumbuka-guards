/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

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
 * bound to; it holds the writer, a second writer and an identity without any
 * role. The second realm, {@value #OTHER_REALM}, is another tenant with one
 * member. Every user has a fixed id, which is the {@code sub} of its tokens, so
 * the SQL file of a service's probe fixture can grant it rights by name
 * ({@code {subject.writer}} and the like, see {@link Placeholders}). Which
 * rights an identity holds in a service is the service's data, never the
 * token's: the realms carry no role of any service.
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

    /** The resources of the two realms, with {@value #AUDIENCE} where the service's audience goes. */
    static final List<String> RESOURCES = List.of("kit-realm.json", "kit-realm-other.json");

    static final String AUDIENCE = "@AUDIENCE@";

    /** The users of the two realms. */
    public enum Identity {

        /** The caller every probe writes and reads as: the fixture grants it the visible scope. */
        WRITER("probe-writer", "7b9d2c4e-1a3f-4e5b-8c6d-0f1e2d3c4b5a", REALM),

        /** A second caller of the same tenant: the fixture grants it the visible scope as well. */
        SECOND("probe-second", "2c8e4a6b-3d5f-4a7c-9e1b-6d4c2b0a8f7e", REALM),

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
        if (!RESOURCES.contains(resource)) {
            throw new IllegalArgumentException("no realm of the kit is named " + resource);
        }
        if (audience == null || audience.isBlank() || audience.contains("\"") || audience.contains("\\")) {
            throw new IllegalArgumentException("the audience must be a plain text, not '" + audience + "'");
        }
        try (InputStream in = KitRealm.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("the realm " + resource + " is not beside " + KitRealm.class.getName());
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace(AUDIENCE, audience);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
