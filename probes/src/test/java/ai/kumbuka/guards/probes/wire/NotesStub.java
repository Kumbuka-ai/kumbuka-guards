/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes.wire;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.ProfileKind;
import ai.kumbuka.guards.probes.ProbeFixture;
import ai.kumbuka.guards.probes.ServiceUnderTest;
import ai.kumbuka.guards.probes.TestServices;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A service of notes the unit tests of the wire probes serve themselves, on
 * both surfaces, that keeps C7.4 and C7.8: a null argument is an absent one,
 * an undeclared argument is refused as {@code ARGUMENT_UNKNOWN} with
 * {@code data.accepts}. It assigns every note a number of its own and answers
 * it under {@code fields.number}, as a service does that hands out the
 * identity of what it creates. Its listing reads {@code fields} as a filter
 * and refuses a filter on a field it does not know with
 * {@code PREDICATE_UNKNOWN} (C8.7).
 *
 * <p>Each defect is switched on alone, for the test that shows a probe still
 * reports a real departure. A member on {@code _at} is switched on as a
 * {@link Stamp}: it says when a note was last written, so it differs between
 * two notes and is no departure, or it is a text that differs as well.
 */
final class NotesStub implements AutoCloseable {

    /** A departure the stub is to make. */
    enum Defect {

        /** Stores {@code fields.body} sent as null as the text {@code null}, so null and absence answer apart. */
        NULL_BODY_KEPT,

        /** Drops an undeclared member inside the {@code fields} of a create silently. */
        CREATE_FIELDS_OPEN,

        /** Drops an undeclared argument of the listing silently, at the top level and in the query. */
        LIST_OPEN,

        /** Answers a note without a body with {@code fields.body} as JSON {@code null}. */
        NULL_BODY_SHOWN,

        /**
         * Stores the title of a create that sends {@code fields.body} as null as the text
         * {@code probe <unique>}, so that its answer spells out the text {@code <unique>} where the
         * create that leaves the body out answers its own unique value.
         */
        TITLE_UNIQUE_SPELLED
    }

    /** A member on {@code _at} the stub answers at the top level of every note, its value differing per write. */
    enum Stamp {

        /** {@code changed_at}: the instant of the last write, after RFC 3339. */
        CHANGED_AT,

        /** {@code something_at}: a text naming the write, no instant. */
        SOMETHING_AT_TEXT,

        /**
         * {@code changed_at}: on an odd write the instant {@code 2026-12-19T08:00:00Z}, on an even one the
         * text {@code <instant>}, so that two consecutive writes answer an instant against a text.
         */
        CHANGED_AT_INSTANT_OR_TEXT
    }

    private static final Instant EPOCH = Instant.parse("2026-12-19T08:00:00Z");
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Set<String> NOTE_FIELDS = Set.of("title", "body");
    private static final Map<String, Set<String>> TOP = Map.of(
        "create_note", Set.of("scope", "fields"),
        "read_note", Set.of("address"),
        "update_note", Set.of("address", "conflict_token", "fields"),
        "list_notes", Set.of("scope", "fields", "page_size", "after"));
    private static final Map<String, String> REST_NAMES = Map.of("create_note", "note.create", "read_note",
        "note.read", "update_note", "note.update", "list_notes", "note.list");

    private final Set<Defect> defects;
    private final Set<Stamp> stamps;
    private final AtomicInteger numbers = new AtomicInteger();
    private final AtomicInteger writes = new AtomicInteger();
    private final Map<Integer, Map<String, Object>> notes = new ConcurrentHashMap<>();
    private final HttpServer server;

    NotesStub(Defect... defects) throws IOException {
        this(Set.of(), defects);
    }

    NotesStub(Set<Stamp> stamps, Defect... defects) throws IOException {
        this.defects = Set.of(defects);
        this.stamps = Set.copyOf(stamps);
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/realms/", exchange -> answer(exchange, 200, Map.of("access_token", "h.e30.s")));
        server.createContext("/api/declaration", exchange -> answer(exchange, 200, declaration()));
        server.createContext("/api/", this::rest);
        server.createContext("/mcp", this::mcp);
        server.start();
    }

    /** The stub as the service under test of a probe, described by {@code fixture}. */
    ServiceUnderTest service(ProbeFixture fixture) {
        URI base = URI.create("http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort());
        GuardProfile profile = new GuardProfile(ProfileKind.SERVICE, "stub", "ai.kumbuka.stub", List.of(), Map.of());
        return TestServices.isolated(profile, fixture, base, () -> "", () -> { });
    }

    @Override
    public void close() {
        server.stop(0);
    }

    private static Map<String, Object> declaration() {
        List<Object> calls = new ArrayList<>();
        calls.add(call("create_note", List.of(argument("scope", true, false), argument("title", true, true),
            argument("body", false, true))));
        calls.add(call("read_note", List.of(argument("address", true, false))));
        calls.add(call("update_note", List.of(argument("address", true, false),
            argument("conflict_token", true, false), argument("title", false, true), argument("body", false, true))));
        calls.add(call("list_notes", List.of(argument("scope", true, false), argument("fields", false, false),
            argument("page_size", false, false), argument("after", false, false))));
        return Map.of("scheme", "stub", "calls", calls);
    }

    private static Map<String, Object> call(String identity, List<Object> arguments) {
        return Map.of("identity", identity, "rest_name", REST_NAMES.get(identity), "arguments", arguments);
    }

    private static Map<String, Object> argument(String name, boolean required, boolean inFields) {
        Map<String, Object> argument = new LinkedHashMap<>();
        argument.put("name", name);
        argument.put("required", required);
        argument.put("placement", inFields ? "FIELDS" : "TOP");
        return argument;
    }

    // ---------------------------------------------------------------- MCP

    @SuppressWarnings("unchecked")
    private void mcp(HttpExchange exchange) throws IOException {
        Map<String, Object> envelope = JSON.readValue(exchange.getRequestBody(), Map.class);
        Map<String, Object> params = (Map<String, Object>) envelope.get("params");
        String tool = String.valueOf(params.get("name"));
        Map<String, Object> arguments = params.get("arguments") instanceof Map<?, ?> map
            ? new LinkedHashMap<>((Map<String, Object>) map) : new LinkedHashMap<>();
        Outcome outcome = handle(tool, arguments, null);
        Map<String, Object> structured = outcome.body();
        String text = JSON.writeValueAsString(structured);
        answer(exchange, 200, Map.of("jsonrpc", "2.0", "id", envelope.get("id"), "result",
            Map.of("isError", outcome.status() != 200, "structuredContent", structured,
                "content", List.of(Map.of("type", "text", "text", text)))));
    }

    // ---------------------------------------------------------------- REST

    @SuppressWarnings("unchecked")
    private void rest(HttpExchange exchange) throws IOException {
        String[] parts = exchange.getRequestURI().getPath().substring("/api/".length()).split("/");
        String method = exchange.getRequestMethod();
        Map<String, Object> arguments = new LinkedHashMap<>();
        byte[] sent = exchange.getRequestBody().readAllBytes();
        if (sent.length > 0) {
            arguments.putAll(JSON.readValue(sent, Map.class));
        }
        String query = exchange.getRequestURI().getRawQuery();
        Map<String, Object> parameters = new LinkedHashMap<>();
        if (query != null) {
            for (String pair : query.split("&")) {
                int at = pair.indexOf('=');
                parameters.put(URLDecoder.decode(at < 0 ? pair : pair.substring(0, at), StandardCharsets.UTF_8),
                    at < 0 ? "" : URLDecoder.decode(pair.substring(at + 1), StandardCharsets.UTF_8));
            }
        }
        String tool;
        if (parts.length == 2 && method.equals("POST")) {
            tool = "create_note";
            arguments.put("scope", parts[0]);
        } else if (parts.length == 2 && method.equals("GET")) {
            tool = "list_notes";
            arguments.put("scope", parts[0]);
        } else if (parts.length == 3 && (method.equals("GET") || method.equals("PATCH"))) {
            tool = method.equals("GET") ? "read_note" : "update_note";
            arguments.put("address", "stub://" + String.join("/", parts));
            String match = exchange.getRequestHeaders().getFirst("If-Match");
            if (match != null) {
                arguments.put("conflict_token", match.replace("\"", ""));
            }
        } else {
            answer(exchange, 404, Map.of("reason", "NOT_FOUND"));
            return;
        }
        Set<String> accepted = tool.equals("list_notes") ? Set.of("page_size", "after") : Set.of();
        for (String parameter : parameters.keySet()) {
            if (!accepted.contains(parameter) && !(tool.equals("list_notes") && defects.contains(Defect.LIST_OPEN))) {
                Outcome refused = unknown(accepted);
                answer(exchange, refused.status(), refused.body());
                return;
            }
        }
        Outcome outcome = handle(tool, arguments, sent.length > 0 ? JSON.readValue(sent, Map.class) : Map.of());
        answer(exchange, outcome.status(), outcome.body());
    }

    // ---------------------------------------------------------------- the calls

    private record Outcome(int status, Map<String, Object> body) {
    }

    /**
     * One call, the same on both surfaces. {@code body} is the REST body as
     * sent, whose top level the call checks on its own; null on MCP.
     */
    @SuppressWarnings("unchecked")
    private Outcome handle(String tool, Map<String, Object> arguments, Map<String, Object> body) {
        Set<String> top = TOP.get(tool);
        if (top == null) {
            return refusal(404, "NOT_FOUND", Map.of());
        }
        if (body != null) {
            for (String name : body.keySet()) {
                if (!name.equals("fields")) {
                    return unknown(Set.of("fields"));
                }
            }
        }
        boolean bodyNull = arguments.get("fields") instanceof Map<?, ?> f && f.containsKey("body") && f.get("body") == null;
        boolean bodyNullKept = defects.contains(Defect.NULL_BODY_KEPT) && bodyNull;
        absentNulls(arguments);
        if (tool.equals("list_notes") && defects.contains(Defect.LIST_OPEN)) {
            arguments.keySet().retainAll(top);
        }
        for (String name : arguments.keySet()) {
            if (!top.contains(name)) {
                return unknown(top);
            }
        }
        Map<String, Object> fields = arguments.get("fields") instanceof Map<?, ?> map
            ? new LinkedHashMap<>((Map<String, Object>) map) : new LinkedHashMap<>();
        if (arguments.containsKey("fields") && !(arguments.get("fields") instanceof Map<?, ?>)) {
            return refusal(400, "ARGUMENT_INVALID", Map.of("offenders", List.of("fields")));
        }
        if (tool.equals("list_notes")) {
            for (String filter : fields.keySet()) {
                if (!filter.equals("title")) {
                    return refusal(422, "PREDICATE_UNKNOWN", Map.of("offenders", List.of("fields")));
                }
            }
            return new Outcome(200, Map.of("items", notes.values().stream().map(this::shown).toList()));
        }
        if (fields.keySet().stream().anyMatch(name -> !NOTE_FIELDS.contains(name))) {
            if (tool.equals("create_note") && defects.contains(Defect.CREATE_FIELDS_OPEN)) {
                fields.keySet().retainAll(NOTE_FIELDS);
            } else {
                return unknown(NOTE_FIELDS);
            }
        }
        if (bodyNullKept) {
            fields.put("body", "null");
        }
        if (bodyNull && tool.equals("create_note") && defects.contains(Defect.TITLE_UNIQUE_SPELLED)) {
            fields.put("title", "probe <unique>");
        }
        switch (tool) {
            case "create_note" -> {
                if (!arguments.containsKey("scope") || !fields.containsKey("title")) {
                    return refusal(400, "ARGUMENT_MISSING", Map.of("offenders",
                        List.of(arguments.containsKey("scope") ? "fields.title" : "scope")));
                }
                int number = numbers.incrementAndGet();
                Map<String, Object> note = new LinkedHashMap<>(fields);
                note.put("number", number);
                note.put("scope", arguments.get("scope"));
                note.put("token", "t" + number + "-1");
                stamp(note);
                notes.put(number, note);
                return new Outcome(200, shown(note));
            }
            case "read_note" -> {
                Map<String, Object> note = find(arguments);
                if (note == null) {
                    return arguments.containsKey("address") ? refusal(404, "NOT_FOUND", Map.of())
                        : refusal(400, "ARGUMENT_MISSING", Map.of("offenders", List.of("address")));
                }
                return new Outcome(200, shown(note));
            }
            default -> {
                Map<String, Object> note = find(arguments);
                if (note == null) {
                    return arguments.containsKey("address") ? refusal(404, "NOT_FOUND", Map.of())
                        : refusal(400, "ARGUMENT_MISSING", Map.of("offenders", List.of("address")));
                }
                if (!arguments.containsKey("conflict_token")) {
                    return refusal(428, "CONFLICT_TOKEN_MISSING", Map.of());
                }
                if (!note.get("token").equals(arguments.get("conflict_token"))) {
                    return refusal(412, "CONFLICT_TOKEN_STALE", Map.of());
                }
                note.putAll(fields);
                String token = String.valueOf(note.get("token"));
                note.put("token", token.substring(0, token.indexOf('-') + 1)
                    + (Integer.parseInt(token.substring(token.indexOf('-') + 1)) + 1));
                stamp(note);
                return new Outcome(200, shown(note));
            }
        }
    }

    /** Writes the members on {@code _at} the stub is switched on for, each with the count of this write. */
    private void stamp(Map<String, Object> note) {
        int write = writes.incrementAndGet();
        if (stamps.contains(Stamp.CHANGED_AT)) {
            note.put("changed_at", EPOCH.plusMillis(write).toString());
        }
        if (stamps.contains(Stamp.SOMETHING_AT_TEXT)) {
            note.put("something_at", "write " + write);
        }
        if (stamps.contains(Stamp.CHANGED_AT_INSTANT_OR_TEXT)) {
            note.put("changed_at", write % 2 == 1 ? EPOCH.toString() : "<instant>");
        }
    }

    /** Null and absence are one thing: a null member is taken out, at the top level and inside fields (C7.4). */
    @SuppressWarnings("unchecked")
    private static void absentNulls(Map<String, Object> arguments) {
        arguments.values().removeIf(value -> value == null);
        if (arguments.get("fields") instanceof Map<?, ?> fields) {
            Map<String, Object> copy = new LinkedHashMap<>((Map<String, Object>) fields);
            copy.values().removeIf(value -> value == null);
            arguments.put("fields", copy);
        }
    }

    private Map<String, Object> find(Map<String, Object> arguments) {
        if (!(arguments.get("address") instanceof String address) || !address.startsWith("stub://visible/notes/")) {
            return null;
        }
        try {
            return notes.get(Integer.parseInt(address.substring("stub://visible/notes/".length())));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Map<String, Object> shown(Map<String, Object> note) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("number", note.get("number"));
        fields.put("title", note.get("title"));
        if (note.containsKey("body") || defects.contains(Defect.NULL_BODY_SHOWN)) {
            fields.put("body", note.get("body"));
        }
        Map<String, Object> shown = new LinkedHashMap<>();
        shown.put("address", "stub://" + note.get("scope") + "/notes/" + note.get("number"));
        shown.put("conflict_token", note.get("token"));
        for (String stamp : List.of("changed_at", "something_at")) {
            if (note.containsKey(stamp)) {
                shown.put(stamp, note.get(stamp));
            }
        }
        shown.put("fields", fields);
        return shown;
    }

    private static Outcome unknown(Set<String> accepts) {
        return refusal(400, "ARGUMENT_UNKNOWN", Map.of("accepts", accepts.stream().sorted().toList()));
    }

    private static Outcome refusal(int status, String reason, Map<String, Object> data) {
        return new Outcome(status, Map.of("reason", reason, "data", data));
    }

    private static void answer(HttpExchange exchange, int status, Object body) throws IOException {
        byte[] bytes = JSON.writeValueAsBytes(body);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
        exchange.close();
    }
}
