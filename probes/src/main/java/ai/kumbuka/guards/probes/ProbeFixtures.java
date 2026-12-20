/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reads a probe fixture from the class path and refuses one the kit cannot
 * trust, as {@code GuardProfiles} refuses a profile.
 *
 * <p>Every refusal is a {@link ProbeFixtureException} naming the resource and
 * the field: a missing resource, a key the format does not know at any level,
 * a missing required field, a role the probes need and the fixture lacks, an
 * HTTP method or a path that cannot be a call, a placeholder the kit does not
 * know, an SQL file that is not on the class path, an assigned member that
 * is no path of member names, and an unrouted depth that is no whole number
 * from 1 to 8.
 *
 * <pre>
 * scopes:
 *   visible: probe-notes            # the writer of the kit realm sees and writes it
 *   invisible: other-notes          # it exists, and the writer does not see it
 *   locked: locked-notes            # optional: a locked scope the writer and the reader see
 * addresses:
 *   absent: notes://probe-notes/note/999999      # well formed, nothing there
 *   invisible: notes://other-notes/note/1        # an object the writer does not see
 *   unrouted_depth: 1                            # optional: marker segments below the address, the depth the service routes nothing at
 * database:
 *   before: [probe/roles.sql]       # run before the service starts
 *   after: [probe/directory.sql]    # run once it is ready
 *   grants:                         # the runtime role's privileges, per relation
 *     notes.note: SELECT, INSERT, UPDATE, DELETE
 *     platform.scope_access: SELECT
 * calls:
 *   create:
 *     rest: {method: POST, path: "/api/{scope}/note", body: {fields: {title: "probe {unique}"}}}
 *     mcp: {tool: notes_create, arguments: {scope: "{scope}", selector: note, fields: {title: "probe {unique}"}}}
 *   read:   ...                     # {address} and {path} name the object
 *   update: ...
 *   list:   ...
 *   remove: ...                     # optional
 * assigned: [fields.number]         # optional: members of an answer the service assigns to each object
 * </pre>
 *
 * <p>{@code addresses.unrouted_depth} is the number of segments of the kit's
 * marker the probes append to the REST path of an address to ask a path they
 * expect no route to carry. Without it the depth is 1. A service whose
 * addresses carry further objects below an object (a part of a document below
 * the document) names the depth from which it routes nothing any more, 2 where
 * one level of objects lies below an object. Nothing here checks that choice:
 * where the service routes something at that depth, it does not answer
 * {@code NOT_FOUND} 404 and the probe is red.
 */
public final class ProbeFixtures {

    /** The class path resource a service carries its probe fixture in. */
    public static final String DEFAULT_RESOURCE = "kumbuka-guards-probe.yaml";

    /** The placeholders of a call's template. */
    public static final List<String> CALL_PLACEHOLDERS = List.of("scope", "address", "path", "unique");

    private static final Set<String> TOP = Set.of("scopes", "addresses", "database", "calls", "assigned");
    private static final Set<String> SCOPES = Set.of("visible", "invisible", "locked");
    /** The least and the greatest depth below an object at which a service may say nothing is routed. */
    public static final int MIN_UNROUTED_DEPTH = 1;
    public static final int MAX_UNROUTED_DEPTH = 8;

    private static final Set<String> ADDRESSES = Set.of("absent", "invisible", "unrouted_depth");
    private static final Set<String> DATABASE = Set.of("before", "after", "grants");
    private static final java.util.regex.Pattern RELATION =
        java.util.regex.Pattern.compile("[a-z_][a-z0-9_]{0,62}\\.[a-z_][a-z0-9_]{0,62}");
    private static final Set<String> CALL = Set.of("rest", "mcp");
    private static final Set<String> REST = Set.of("method", "path", "query", "body");
    private static final Set<String> MCP = Set.of("tool", "arguments");
    private static final Set<String> METHODS = Set.of("GET", "POST", "PATCH", "PUT", "DELETE");
    private static final java.util.regex.Pattern MEMBER_PATH =
        java.util.regex.Pattern.compile("[a-z_][a-z0-9_]*(\\.[a-z_][a-z0-9_]*)*");

    private ProbeFixtures() {
    }

    /** The probe fixture of the service under test, from {@value #DEFAULT_RESOURCE}. */
    public static ProbeFixture load() {
        return load(DEFAULT_RESOURCE);
    }

    /** The probe fixture in the class path resource {@code resource}. */
    public static ProbeFixture load(String resource) {
        JsonNode root = read(resource);
        if (!root.isObject()) {
            throw new ProbeFixtureException(resource, "the fixture must be a mapping of keys");
        }
        unknown(resource, "", root, TOP);
        JsonNode scopes = object(resource, "scopes", root.get("scopes"), true);
        unknown(resource, "scopes.", scopes, SCOPES);
        JsonNode addresses = object(resource, "addresses", root.get("addresses"), true);
        unknown(resource, "addresses.", addresses, ADDRESSES);
        ProbeFixture.Addresses addressed = new ProbeFixture.Addresses(
            address(resource, "addresses.absent", addresses.get("absent")),
            address(resource, "addresses.invisible", addresses.get("invisible")),
            depth(resource, "addresses.unrouted_depth", addresses.get("unrouted_depth")));
        JsonNode database = object(resource, "database", root.get("database"), false);
        unknown(resource, "database.", database, DATABASE);
        JsonNode calls = object(resource, "calls", root.get("calls"), true);
        Set<String> roles = java.util.Arrays.stream(ProbeFixture.Role.values()).map(ProbeFixture.Role::key)
            .collect(Collectors.toSet());
        unknown(resource, "calls.", calls, roles);
        Map<ProbeFixture.Role, ProbeFixture.Call> byRole = new EnumMap<>(ProbeFixture.Role.class);
        for (ProbeFixture.Role role : ProbeFixture.Role.values()) {
            JsonNode call = calls.get(role.key());
            if (call == null || call.isNull()) {
                if (role.required()) {
                    throw new ProbeFixtureException(resource, "calls." + role.key() + ": required; the probes "
                        + "need the call that plays this role");
                }
                continue;
            }
            byRole.put(role, call(resource, "calls." + role.key(), call));
        }
        Optional<String> locked = scopes.get("locked") == null || scopes.get("locked").isNull()
            ? Optional.empty() : Optional.of(text(resource, "scopes.locked", scopes.get("locked")));
        return new ProbeFixture(resource,
            new ProbeFixture.Scopes(text(resource, "scopes.visible", scopes.get("visible")),
                text(resource, "scopes.invisible", scopes.get("invisible")), locked),
            addressed,
            new ProbeFixture.Database(sql(resource, "database.before", database.get("before")),
                sql(resource, "database.after", database.get("after")),
                grants(resource, database.get("grants"))),
            byRole, assigned(resource, root.get("assigned")));
    }

    /** The members the service assigns to each object: paths of member names from the answer's top level. */
    private static List<String> assigned(String resource, JsonNode node) {
        List<String> paths = new ArrayList<>();
        if (node == null || node.isNull()) {
            return paths;
        }
        if (!node.isArray()) {
            throw new ProbeFixtureException(resource, "assigned: must be a list of member paths");
        }
        for (int i = 0; i < node.size(); i++) {
            String path = text(resource, "assigned[" + i + "]", node.get(i));
            if (!MEMBER_PATH.matcher(path).matches()) {
                throw new ProbeFixtureException(resource, "assigned[" + i + "]: '" + path + "' is no member path; "
                    + "write the members from the top level of the answer, joined by dots (fields.number)");
            }
            paths.add(path);
        }
        return paths;
    }

    /** The grants of the runtime role, per relation {@code schema.name}: privileges of PostgreSQL, by commas. */
    private static Map<String, Set<String>> grants(String resource, JsonNode node) {
        Map<String, Set<String>> grants = new LinkedHashMap<>();
        JsonNode given = object(resource, "database.grants", node, false);
        for (Iterator<Map.Entry<String, JsonNode>> members = given.fields(); members.hasNext(); ) {
            Map.Entry<String, JsonNode> member = members.next();
            String field = "database.grants." + member.getKey();
            if (!RELATION.matcher(member.getKey()).matches()) {
                throw new ProbeFixtureException(resource, field + ": '" + member.getKey() + "' is no relation; write "
                    + "it as <schema>.<name> in lower case");
            }
            Set<String> privileges = new java.util.LinkedHashSet<>();
            for (String privilege : text(resource, field, member.getValue()).split(",")) {
                String named = privilege.strip();
                if (!ServiceDatabase.PRIVILEGES.contains(named)) {
                    throw new ProbeFixtureException(resource, field + ": '" + named + "' is not one of "
                        + ServiceDatabase.PRIVILEGES);
                }
                privileges.add(named);
            }
            grants.put(member.getKey(), privileges);
        }
        return grants;
    }

    private static ProbeFixture.Call call(String resource, String field, JsonNode node) {
        JsonNode call = object(resource, field, node, true);
        unknown(resource, field + ".", call, CALL);
        JsonNode rest = object(resource, field + ".rest", call.get("rest"), true);
        unknown(resource, field + ".rest.", rest, REST);
        String method = text(resource, field + ".rest.method", rest.get("method"));
        if (!METHODS.contains(method)) {
            throw new ProbeFixtureException(resource, field + ".rest.method: '" + method + "' is not one of "
                + METHODS.stream().sorted().toList());
        }
        String path = text(resource, field + ".rest.path", rest.get("path"));
        if (!path.startsWith("/") && !path.startsWith("{path}")) {
            throw new ProbeFixtureException(resource, field + ".rest.path: '" + path + "' is no path; write it from "
                + "the root, /api/..., or from the address of the object, {path}");
        }
        placeholders(resource, field + ".rest.path", path);
        Map<String, String> query = new LinkedHashMap<>();
        JsonNode parameters = object(resource, field + ".rest.query", rest.get("query"), false);
        parameters.fields().forEachRemaining(parameter -> {
            String where = field + ".rest.query." + parameter.getKey();
            if (!parameter.getValue().isValueNode() || parameter.getValue().isNull()) {
                throw new ProbeFixtureException(resource, where + ": must be a value");
            }
            placeholders(resource, where, parameter.getValue().asText());
            query.put(parameter.getKey(), parameter.getValue().asText());
        });
        Optional<JsonNode> body = Optional.empty();
        if (rest.get("body") != null && !rest.get("body").isNull()) {
            JsonNode given = rest.get("body");
            if (!given.isObject()) {
                throw new ProbeFixtureException(resource, field + ".rest.body: must be a JSON object");
            }
            template(resource, field + ".rest.body", given);
            body = Optional.of(given);
        }
        JsonNode mcp = object(resource, field + ".mcp", call.get("mcp"), true);
        unknown(resource, field + ".mcp.", mcp, MCP);
        String tool = text(resource, field + ".mcp.tool", mcp.get("tool"));
        JsonNode arguments = object(resource, field + ".mcp.arguments", mcp.get("arguments"), true);
        template(resource, field + ".mcp.arguments", arguments);
        return new ProbeFixture.Call(new ProbeFixture.Rest(method, path, query, body),
            new ProbeFixture.Mcp(tool, arguments));
    }

    private static void template(String resource, String field, JsonNode node) {
        if (node.isTextual()) {
            placeholders(resource, field, node.asText());
        } else if (node.isObject()) {
            node.fields().forEachRemaining(member -> template(resource, field + "." + member.getKey(),
                member.getValue()));
        } else if (node.isArray()) {
            for (int i = 0; i < node.size(); i++) {
                template(resource, field + "[" + i + "]", node.get(i));
            }
        }
    }

    private static void placeholders(String resource, String field, String text) {
        try {
            Placeholders.check(field, text, CALL_PLACEHOLDERS);
        } catch (IllegalStateException e) {
            throw new ProbeFixtureException(resource, e.getMessage());
        }
    }

    private static String address(String resource, String field, JsonNode node) {
        String address = text(resource, field, node);
        int scheme = address.indexOf("://");
        if (scheme <= 0 || address.indexOf('/', scheme + 3) < 0) {
            throw new ProbeFixtureException(resource, field + ": '" + address + "' is no complete address "
                + "<scheme>://<scope>/...");
        }
        return address;
    }

    /**
     * A whole number from 1 to 8, written as a number; 1 only where the key is absent. A key that is
     * present and null is refused like any other value that is no depth.
     */
    private static int depth(String resource, String field, JsonNode node) {
        if (node == null) {
            return MIN_UNROUTED_DEPTH;
        }
        if (!node.isIntegralNumber() || !node.canConvertToInt() || node.intValue() < MIN_UNROUTED_DEPTH
                || node.intValue() > MAX_UNROUTED_DEPTH) {
            throw new ProbeFixtureException(resource, field + ": '" + node + "' is no depth; write a whole number "
                + "from " + MIN_UNROUTED_DEPTH + " to " + MAX_UNROUTED_DEPTH + ", the segments below the address of "
                + "an object from which the service routes nothing");
        }
        return node.intValue();
    }

    private static List<String> sql(String resource, String field, JsonNode node) {
        List<String> files = new ArrayList<>();
        if (node == null || node.isNull()) {
            return files;
        }
        if (!node.isArray()) {
            throw new ProbeFixtureException(resource, field + ": must be a list of class path resources");
        }
        for (int i = 0; i < node.size(); i++) {
            String file = text(resource, field + "[" + i + "]", node.get(i));
            if (locate(file) == null) {
                throw new ProbeFixtureException(resource, field + "[" + i + "]: '" + file
                    + "' is not on the class path");
            }
            files.add(file);
        }
        return files;
    }

    private static JsonNode object(String resource, String field, JsonNode node, boolean required) {
        if (node == null || node.isNull()) {
            if (required) {
                throw new ProbeFixtureException(resource, field + ": required and must not be empty");
            }
            return com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode();
        }
        if (!node.isObject()) {
            throw new ProbeFixtureException(resource, field + ": must be a mapping of keys");
        }
        return node;
    }

    private static String text(String resource, String field, JsonNode node) {
        if (node == null || node.isNull() || (node.isTextual() && node.asText().isBlank())) {
            throw new ProbeFixtureException(resource, field + ": required and must not be empty");
        }
        if (!node.isValueNode()) {
            throw new ProbeFixtureException(resource, field + ": must be a value");
        }
        return node.asText().strip();
    }

    private static void unknown(String resource, String prefix, JsonNode node, Set<String> known) {
        for (Iterator<String> names = node.fieldNames(); names.hasNext(); ) {
            String name = names.next();
            if (!known.contains(name)) {
                throw new ProbeFixtureException(resource, prefix + name + ": unknown key, expected one of "
                    + known.stream().sorted().collect(Collectors.joining(", ")));
            }
        }
    }

    private static JsonNode read(String resource) {
        URL url = locate(resource);
        if (url == null) {
            throw new ProbeFixtureException(resource, "not found on the class path");
        }
        try (InputStream in = url.openStream()) {
            JsonNode root = new YAMLMapper().readTree(in);
            if (root == null || root.isMissingNode()) {
                throw new ProbeFixtureException(resource, "the fixture is empty");
            }
            return root;
        } catch (IOException e) {
            throw new ProbeFixtureException(resource, "not readable as YAML: " + e.getMessage(), e);
        }
    }

    static URL locate(String resource) {
        ClassLoader context = Thread.currentThread().getContextClassLoader();
        URL url = context == null ? null : context.getResource(resource);
        return url != null ? url : ProbeFixtures.class.getClassLoader().getResource(resource);
    }
}
