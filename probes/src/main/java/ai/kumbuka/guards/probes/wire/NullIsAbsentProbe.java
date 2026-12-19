/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes.wire;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.probes.Answer;
import ai.kumbuka.guards.probes.Bindings;
import ai.kumbuka.guards.probes.Caller;
import ai.kumbuka.guards.probes.Json;
import ai.kumbuka.guards.probes.McpResult;
import ai.kumbuka.guards.probes.ProbeFixtureException;
import ai.kumbuka.guards.probes.ProbeFixture.Role;
import ai.kumbuka.guards.probes.ServiceExtension;
import ai.kumbuka.guards.probes.ServiceUnderTest;
import ai.kumbuka.guards.statics.Findings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * JSON {@code null} on an argument means the argument was not sent, on every
 * path and at every depth (C7.4, DEC-0043 R17).
 *
 * <p>On MCP, every optional argument the declaration gives the create tool and
 * the fixture's create leaves out is sent once as {@code null}, top level and
 * under {@code fields}, and the answer is compared with the create that leaves
 * it out. Every member of the fixture's change is sent once as {@code null} and
 * once left out, each against a fresh object, and the two answers are compared;
 * on REST the same for every member of the fixture's body, under its
 * {@code fields} or, where the body is flat, at its top level, and
 * {@code fields} itself as {@code null} against an empty body. What a write changes between two
 * otherwise equal calls -- the address, the conflict token, the instants and
 * the unique value of the fixture -- is taken out before the comparison: the
 * instants are {@code created_at}, {@code updated_at} and every other member
 * whose name ends in {@code _at} and whose value is an instant after RFC 3339
 * in both answers, while a member on {@code _at} that holds anything else in
 * either answer is compared as it stands. So is every member the fixture
 * names under {@code assigned}: what the service
 * assigns to each object it lays down, such as a number it hands out
 * ({@code fields.number}). A path there that names an argument of the create or
 * the update is refused, since leaving it out could hide a finding. In the
 * comparison the unique value of each call stands for the unique value of the
 * other, while a text that only reads {@code <unique>} is compared as it
 * stands, and {@code null} compares apart from every text, {@code "null"}
 * included. A required argument sent as {@code null} is {@code ARGUMENT_MISSING}.
 *
 * <p>Admits no declared departure: C7.4 holds for every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class NullIsAbsentProbe {

    private static final Set<String> VOLATILE = Set.of("address", "conflict_token", "created_at", "updated_at");
    private static final String INSTANT_SUFFIX = "_at";
    private static final Pattern RFC_3339 = Pattern.compile(
        "\\d{4}-\\d{2}-\\d{2}[Tt]\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?([Zz]|[+-]\\d{2}:\\d{2})");

    @Test
    void null_and_absence_answer_alike_on_both_surfaces(GuardProfile profile, ServiceUnderTest service) {
        Findings findings = Findings.of(profile, NullIsAbsentProbe.class, "C7.4");
        Caller writer = service.writer();
        String scope = service.fixture().scopes().visible();
        Set<String> assigned = assigned(service, scope);

        Bindings left = Bindings.in(scope);
        Bindings nulled = Bindings.in(scope);
        Map<String, Object> asNull = service.arguments(Role.CREATE, nulled);
        List<String> sentAsNull = new ArrayList<>();
        for (Map<String, Object> argument : declared(service, service.tool(Role.CREATE))) {
            String name = String.valueOf(argument.get("name"));
            if (Boolean.TRUE.equals(argument.get("required"))) {
                continue;
            }
            if ("FIELDS".equals(argument.get("placement"))) {
                Map<String, Object> fields = fields(asNull);
                if (!fields.containsKey(name)) {
                    fields.put(name, null);
                    sentAsNull.add("fields." + name);
                }
            } else if (!asNull.containsKey(name)) {
                asNull.put(name, null);
                sentAsNull.add(name);
            }
        }
        McpResult created = writer.tool(service.tool(Role.CREATE), service.arguments(Role.CREATE, left));
        McpResult createdWithNulls = writer.tool(service.tool(Role.CREATE), asNull);
        compare(findings, assigned, "MCP create with " + sentAsNull + " sent as null", left.unique(),
            created.structured(), nulled.unique(), createdWithNulls.structured());

        Map<String, Object> update = service.arguments(Role.UPDATE, Bindings.in(scope).at("unused"));
        for (String name : fields(update).keySet()) {
            mcpChange(findings, assigned, service, writer, scope, name);
        }
        for (String name : members(service.restBody(Role.UPDATE, Bindings.in(scope).at("unused"))).keySet()) {
            restChange(findings, assigned, service, writer, scope, name);
        }
        restFieldsNull(findings, assigned, service, writer, scope);

        Map<String, Object> read = service.arguments(Role.READ, Bindings.in(scope).at(service.fixture().addresses().absent()));
        String required = read.keySet().stream().findFirst().orElse(null);
        if (required != null) {
            read.put(required, null);
            McpResult missing = writer.tool(service.tool(Role.READ), read);
            Object offenders = missing.at("data.offenders");
            if (!"ARGUMENT_MISSING".equals(missing.reason())
                    || !(offenders instanceof List<?> list && list.contains(required))) {
                findings.add("MCP read with " + required + " sent as null", "answered " + missing + " where "
                    + "ARGUMENT_MISSING naming " + required + " under data.offenders is due");
            }
        }

        findings.assertNoneAdmittingNoDeparture("null and absence are one thing, on every path and at every depth",
            "Read a null argument as an absent one before any check, on both surfaces (C7.4); removing a value "
                + "is the argument clear, never null (C7.7).");
    }

    /**
     * The members the fixture names as assigned by the service; refuses a path
     * that names an argument of the create or the update, or a member that
     * holds one, since leaving such a member out could hide a finding.
     */
    private static Set<String> assigned(ServiceUnderTest service, String scope) {
        Set<String> assigned = new LinkedHashSet<>(service.fixture().assigned());
        for (Role role : List.of(Role.CREATE, Role.UPDATE)) {
            Bindings bindings = Bindings.in(scope).at("unused");
            Set<String> arguments = new LinkedHashSet<>();
            leaves(service.arguments(role, bindings), "", arguments);
            leaves(service.restBody(role, bindings), "", arguments);
            for (Map<String, Object> argument : declared(service, service.tool(role))) {
                String name = String.valueOf(argument.get("name"));
                if ("FIELDS".equals(argument.get("placement"))) {
                    arguments.add("fields." + name);
                } else if (!name.equals("fields")) {
                    arguments.add(name);
                }
            }
            for (String path : assigned) {
                for (String argument : arguments) {
                    if (path.equals(argument) || argument.startsWith(path + ".") || path.startsWith(argument + ".")) {
                        throw new ProbeFixtureException(service.fixture().resource(), "assigned: " + path
                            + " names an argument of " + service.tool(role) + " (" + argument + "); name only "
                            + "members the service assigns, never one the call sends");
                    }
                }
            }
        }
        return assigned;
    }

    /** The paths of the values of {@code arguments}, a member under a map written as its dotted path. */
    @SuppressWarnings("unchecked")
    private static void leaves(Map<String, Object> arguments, String prefix, Set<String> paths) {
        arguments.forEach((name, value) -> {
            if (value instanceof Map<?, ?> map) {
                leaves((Map<String, Object>) map, prefix + name + ".", paths);
            } else {
                paths.add(prefix + name);
            }
        });
    }

    /** One member of the fixture's change, left out against a fresh object and sent as null against another. */
    private static void mcpChange(Findings findings, Set<String> assigned, ServiceUnderTest service, Caller writer,
                                  String scope, String name) {
        Bindings first = Bindings.in(scope);
        Bindings second = Bindings.in(scope);
        Map<String, Object> one = service.create(writer, first);
        Map<String, Object> two = service.create(writer, second);
        Map<String, Object> leftOut = service.arguments(Role.UPDATE, first.at(String.valueOf(one.get("address"))));
        fields(leftOut).remove(name);
        leftOut.put("conflict_token", one.get("conflict_token"));
        Map<String, Object> asNull = service.arguments(Role.UPDATE, second.at(String.valueOf(two.get("address"))));
        fields(asNull).put(name, null);
        asNull.put("conflict_token", two.get("conflict_token"));
        compare(findings, assigned, "MCP update with fields." + name + " sent as null", first.unique(),
            writer.tool(service.tool(Role.UPDATE), leftOut).structured(), second.unique(),
            writer.tool(service.tool(Role.UPDATE), asNull).structured());
    }

    private static void restChange(Findings findings, Set<String> assigned, ServiceUnderTest service,
                                   Caller writer, String scope, String name) {
        Bindings first = Bindings.in(scope);
        Bindings second = Bindings.in(scope);
        Map<String, Object> one = service.create(writer, first);
        Map<String, Object> two = service.create(writer, second);
        Bindings atOne = first.at(String.valueOf(one.get("address")));
        Bindings atTwo = second.at(String.valueOf(two.get("address")));
        Map<String, Object> leftOut = service.restBody(Role.UPDATE, atOne);
        members(leftOut).remove(name);
        Map<String, Object> asNull = service.restBody(Role.UPDATE, atTwo);
        members(asNull).put(name, null);
        Answer absent = service.rest(writer, Role.UPDATE, atOne).json(leftOut)
            .header("If-Match", "\"" + one.get("conflict_token") + "\"").send();
        Answer nulled = service.rest(writer, Role.UPDATE, atTwo).json(asNull)
            .header("If-Match", "\"" + two.get("conflict_token") + "\"").send();
        String path = service.restBody(Role.UPDATE, atOne).get("fields") instanceof Map<?, ?> ? "fields." + name : name;
        compareRest(findings, assigned, "REST update with " + path + " sent as null", first.unique(), absent,
            second.unique(), nulled);
    }

    private static void restFieldsNull(Findings findings, Set<String> assigned, ServiceUnderTest service,
                                       Caller writer, String scope) {
        if (!service.restBody(Role.UPDATE, Bindings.in(scope).at("unused")).containsKey("fields")) {
            return;
        }
        Bindings first = Bindings.in(scope);
        Bindings second = Bindings.in(scope);
        Map<String, Object> one = service.create(writer, first);
        Map<String, Object> two = service.create(writer, second);
        Bindings atOne = first.at(String.valueOf(one.get("address")));
        Bindings atTwo = second.at(String.valueOf(two.get("address")));
        Map<String, Object> leftOut = service.restBody(Role.UPDATE, atOne);
        leftOut.remove("fields");
        Map<String, Object> asNull = service.restBody(Role.UPDATE, atTwo);
        asNull.put("fields", null);
        Answer absent = service.rest(writer, Role.UPDATE, atOne).json(leftOut)
            .header("If-Match", "\"" + one.get("conflict_token") + "\"").send();
        Answer nulled = service.rest(writer, Role.UPDATE, atTwo).json(asNull)
            .header("If-Match", "\"" + two.get("conflict_token") + "\"").send();
        compareRest(findings, assigned, "REST update with fields sent as null", first.unique(), absent,
            second.unique(), nulled);
    }

    private static void compareRest(Findings findings, Set<String> assigned, String what, String uniqueLeft,
                                    Answer left, String uniqueNulled, Answer nulled) {
        if (left.status() != nulled.status()) {
            findings.add(what, "answered " + nulled + " where the call that leaves it out answered " + left);
            return;
        }
        compare(findings, assigned, what, uniqueLeft, left.map(), uniqueNulled, nulled.map());
    }

    private static void compare(Findings findings, Set<String> assigned, String what, String uniqueLeft,
                                Map<String, Object> left, String uniqueNulled, Map<String, Object> nulled) {
        Object a = normalised(left, uniqueLeft, assigned, "");
        Object b = normalised(nulled, uniqueNulled, assigned, "");
        if (!a.equals(b)) {
            findings.add(what, "answered " + b + " where the call that leaves it out answered " + a);
        }
    }

    /**
     * The answer without what a write changes between two calls: the volatile
     * members at every depth, and the assigned members at their paths from the
     * top level, {@code path} being the path of {@code value}; the value of a
     * member on {@code _at} that is an instant after RFC 3339 as an
     * {@link InstantMarker}, which no JSON value is equal to, so that two
     * answers that both hold an instant there compare alike and an answer that
     * holds anything else there -- any text, {@code <instant>} included -- or
     * nothing, compares apart. A text that holds {@code unique} becomes a
     * {@link UniqueText}, equal to a text of the other answer that holds that
     * answer's unique value at the same places and is otherwise the same, and
     * to no text read from JSON, {@code <unique>} included; JSON {@code null}
     * becomes {@link JsonNull#NULL}, equal to no text, {@code "null"} included.
     * A text that would read like either of them, one that holds
     * {@code <unique>} or is {@code <null>}, is shown in quotes.
     */
    @SuppressWarnings("unchecked")
    private static Object normalised(Object value, String unique, Set<String> assigned, String path) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> copy = new LinkedHashMap<>();
            ((Map<String, Object>) map).forEach((key, member) -> {
                String at = path.isEmpty() ? key : path + "." + key;
                if (VOLATILE.contains(key) || assigned.contains(at)) {
                    return;
                }
                copy.put(key, key.endsWith(INSTANT_SUFFIX) && isInstant(member) ? new InstantMarker((String) member)
                    : normalised(member, unique, assigned, at));
            });
            return copy;
        }
        if (value instanceof List<?> list) {
            return list.stream().map(element -> normalised(element, unique, assigned, path + "[]")).toList();
        }
        if (value instanceof String text) {
            if (text.contains(unique)) {
                return new UniqueText(List.of(text.split(Pattern.quote(unique), -1)));
            }
            return text.contains(UniqueText.SHOWN) || text.equals(JsonNull.NULL.toString()) ? new Quoted(text) : text;
        }
        return value == null ? JsonNull.NULL : value;
    }

    /**
     * A text that holds the unique value of its call, as the pieces between
     * its places: equal to every other such text of the same pieces whatever
     * the unique value, equal to no text read from JSON, and shown with
     * {@code <unique>} at those places.
     */
    private record UniqueText(List<String> pieces) {

        private static final String SHOWN = "<unique>";

        @Override
        public String toString() {
            return String.join(SHOWN, pieces);
        }
    }

    /** JSON {@code null} in a normalised answer: equal to no text, shown as {@code <null>}. */
    private enum JsonNull {

        NULL;

        @Override
        public String toString() {
            return "<null>";
        }
    }

    /** A text that reads like a {@link UniqueText} or {@link JsonNull}, equal to the same text and shown in quotes. */
    private record Quoted(String text) {

        @Override
        public String toString() {
            return "\"" + text + "\"";
        }
    }

    /**
     * The marker that stands for an instant in a normalised answer: equal to
     * every other marker whatever the instant, equal to no value read from
     * JSON, and shown with the instant it stands for.
     */
    private static final class InstantMarker {

        private final String text;

        private InstantMarker(String text) {
            this.text = text;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof InstantMarker;
        }

        @Override
        public int hashCode() {
            return InstantMarker.class.hashCode();
        }

        @Override
        public String toString() {
            return "<instant " + text + ">";
        }
    }

    /** Whether {@code value} is a text that is a date-time after RFC 3339 (section 5.6). */
    static boolean isInstant(Object value) {
        if (!(value instanceof String text) || !RFC_3339.matcher(text).matches()) {
            return false;
        }
        try {
            OffsetDateTime.parse(text.toUpperCase(Locale.ROOT));
            return true;
        } catch (DateTimeParseException notAnInstant) {
            return false;
        }
    }

    /** The members of a REST body that name the object's fields: those under fields, or the body itself where it is flat. */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> members(Map<String, Object> body) {
        return body.get("fields") instanceof Map<?, ?> map ? (Map<String, Object>) map : body;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> fields(Map<String, Object> arguments) {
        Object fields = arguments.get("fields");
        if (fields instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        Map<String, Object> created = new LinkedHashMap<>();
        arguments.put("fields", created);
        return created;
    }

    /** The arguments the declaration gives the call of identity {@code tool}. */
    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> declared(ServiceUnderTest service, String tool) {
        if (service.declaration().get("calls") instanceof List<?> calls) {
            for (Object call : calls) {
                if (call instanceof Map<?, ?> map && tool.equals(map.get("identity"))
                        && map.get("arguments") instanceof List<?> arguments) {
                    return (List<Map<String, Object>>) Json.read(Json.write(arguments));
                }
            }
        }
        return List.of();
    }
}
