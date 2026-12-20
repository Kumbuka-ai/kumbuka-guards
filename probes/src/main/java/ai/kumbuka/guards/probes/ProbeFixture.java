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
 * @param addresses an absent and an invisible address, and the depth below an
 *                  object from which nothing is routed
 * @param database  the SQL files run before and after the service starts
 * @param calls     per role, the call on both surfaces
 * @param assigned  the members of an answer the service assigns to each object
 *                  it lays down, as paths from the answer's top level
 *                  ({@code fields.number}); empty where it names none
 */
public record ProbeFixture(String resource, Scopes scopes, Addresses addresses, Database database,
                           Map<Role, Call> calls, List<String> assigned) {

    private static final ObjectMapper JSON = new ObjectMapper();

    public ProbeFixture {
        Objects.requireNonNull(resource, "resource");
        Objects.requireNonNull(scopes, "scopes");
        Objects.requireNonNull(addresses, "addresses");
        Objects.requireNonNull(database, "database");
        calls = Map.copyOf(new EnumMap<>(calls));
        assigned = List.copyOf(assigned);
    }

    /** A fixture that names no assigned member. */
    public ProbeFixture(String resource, Scopes scopes, Addresses addresses, Database database,
                        Map<Role, Call> calls) {
        this(resource, scopes, addresses, database, calls, List.of());
    }

    /**
     * The scope the writer of the kit realm sees and may write in, and a scope
     * that exists and that the writer does not see (another tenant's, which the
     * member of the other tenant sees); and, where the fixture names one, a
     * locked scope that the writer and the reader see.
     */
    public record Scopes(String visible, String invisible, Optional<String> locked) {

        public Scopes(String visible, String invisible) {
            this(visible, invisible, Optional.empty());
        }
    }

    /**
     * A well-formed address in the visible scope at which nothing is, the
     * address of an object that exists in the invisible scope, and the number
     * of segments below the address of an object from which the service routes
     * nothing. That is one for a service whose addresses end at the object; a
     * service whose addresses carry further objects below an object names the
     * depth at which nothing is routed any more.
     *
     * @param unroutedDepth from {@value ProbeFixtures#MIN_UNROUTED_DEPTH} to {@value ProbeFixtures#MAX_UNROUTED_DEPTH}
     */
    public record Addresses(String absent, String invisible, int unroutedDepth) {

        public Addresses {
            if (unroutedDepth < ProbeFixtures.MIN_UNROUTED_DEPTH || unroutedDepth > ProbeFixtures.MAX_UNROUTED_DEPTH) {
                throw new IllegalArgumentException("the unrouted depth is " + unroutedDepth + ", not from "
                    + ProbeFixtures.MIN_UNROUTED_DEPTH + " to " + ProbeFixtures.MAX_UNROUTED_DEPTH);
            }
        }

        /** Addresses of a service that routes nothing below the address of an object. */
        public Addresses(String absent, String invisible) {
            this(absent, invisible, ProbeFixtures.MIN_UNROUTED_DEPTH);
        }
    }

    /**
     * Class path resources of SQL, run as the owner of the service's database:
     * {@code before} ahead of the service's start (roles, the platform's
     * schema), {@code after} once it is ready (rows in tables its migrations
     * made, the seed of the database probes). Both are written with the
     * placeholders of {@link Placeholders}. {@code grants} names, per relation
     * {@code schema.name}, the table privileges the service's runtime role
     * holds on it: the enumerated grants of C19.4, against which the catalogue
     * is held in both directions. A relation it does not name is one the runtime
     * role holds nothing on.
     */
    public record Database(List<String> before, List<String> after, Map<String, java.util.Set<String>> grants) {

        public Database {
            before = List.copyOf(before);
            after = List.copyOf(after);
            java.util.Map<String, java.util.Set<String>> copy = new java.util.TreeMap<>();
            grants.forEach((relation, privileges) -> copy.put(relation, java.util.Set.copyOf(privileges)));
            grants = java.util.Collections.unmodifiableMap(copy);
        }

        public Database(List<String> before, List<String> after) {
            this(before, after, Map.of());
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
