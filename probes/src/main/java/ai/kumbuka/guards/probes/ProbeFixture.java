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

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * What a service tells the black-box probes about itself, from its
 * {@value ProbeFixtures#DEFAULT_RESOURCE}: which of its calls create, read,
 * change and list an object, and with which arguments; which scope the
 * probe's writer sees and which it does not; which address holds nothing and
 * which an object the writer cannot see; and the SQL that lays down the
 * platform's data the service reads (scope directory, grants).
 *
 * <p>The probes hold the rules; this file holds the facts, so that no probe
 * carries a service name, a package or a word of a service's domain.
 * {@link ProbeFixtures} reads it and refuses what it cannot trust.
 *
 * @param resource  the class path resource the fixture was read from
 * @param scopes    the visible and the invisible scope
 * @param addresses an absent and an invisible address
 * @param database  the SQL files run before and after the service starts
 * @param calls     per role, the call on both surfaces
 */
public record ProbeFixture(String resource, Scopes scopes, Addresses addresses, Database database,
                           Map<Role, Call> calls) {

    private static final ObjectMapper JSON = new ObjectMapper();

    public ProbeFixture {
        Objects.requireNonNull(resource, "resource");
        Objects.requireNonNull(scopes, "scopes");
        Objects.requireNonNull(addresses, "addresses");
        Objects.requireNonNull(database, "database");
        calls = Map.copyOf(new EnumMap<>(calls));
    }

    /**
     * The scope the writer of the kit realm sees and may write in, and a scope
     * that exists and that the writer does not see (another tenant's).
     */
    public record Scopes(String visible, String invisible) {
    }

    /**
     * A well-formed address in the visible scope at which nothing is, and the
     * address of an object that exists in the invisible scope.
     */
    public record Addresses(String absent, String invisible) {
    }

    /**
     * Class path resources of SQL, run as the owner of the service's database:
     * {@code before} ahead of the service's start (roles, the platform's
     * schema), {@code after} once it is ready (rows in tables its migrations
     * made). Both are written with the placeholders of {@link Placeholders}.
     */
    public record Database(List<String> before, List<String> after) {

        public Database {
            before = List.copyOf(before);
            after = List.copyOf(after);
        }
    }

    /** The parts a call plays for the probes. */
    public enum Role {

        /** Lays down an object in a scope; required. */
        CREATE(true),

        /** Reads one object by its address; required. */
        READ(true),

        /** Changes an object under its conflict token; required. */
        UPDATE(true),

        /** Lists the objects of a scope a page at a time; required. */
        LIST(true),

        /** Removes an object; optional, read by the probes that need an object gone. */
        REMOVE(false);

        private final boolean required;

        Role(boolean required) {
            this.required = required;
        }

        public boolean required() {
            return required;
        }

        /** The key of the role in the fixture: its name in lower case. */
        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** A call on both surfaces; the two describe the same call with the same arguments. */
    public record Call(Rest rest, Mcp mcp) {
    }

    /**
     * The REST form of a call. The probe adds what it varies itself: the
     * conflict token as {@code If-Match}, the idempotency key as
     * {@code Idempotency-Key}, and the paging arguments as query parameters.
     *
     * @param method the HTTP method
     * @param path   the path, a template
     * @param query  the query parameters, templates
     * @param body   the JSON body, a template; empty where the call takes none
     */
    public record Rest(String method, String path, Map<String, String> query, Optional<JsonNode> body) {

        public Rest {
            query = Map.copyOf(query);
        }
    }

    /**
     * The MCP form of a call. The probe adds {@code conflict_token},
     * {@code idempotency_key}, {@code page_size} and {@code after} as top-level
     * arguments where it varies them.
     *
     * @param tool      the tool name
     * @param arguments the arguments, a template
     */
    public record Mcp(String tool, JsonNode arguments) {
    }

    /** The call that plays {@code role}, where the fixture names one. */
    public Optional<Call> call(Role role) {
        return Optional.ofNullable(calls.get(role));
    }

    /** The call that plays a required {@code role}. */
    public Call required(Role role) {
        return call(role).orElseThrow(() -> new IllegalStateException("the probe fixture names no " + role.key()));
    }

    static ObjectMapper json() {
        return JSON;
    }
}
