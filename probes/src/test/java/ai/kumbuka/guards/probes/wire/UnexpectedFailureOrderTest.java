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
import ai.kumbuka.guards.probes.ProbeFixture.Role;
import ai.kumbuka.guards.probes.TestServices;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The order of {@link UnexpectedFailureProbe}: everything it takes from the
 * declaration is read before it stops the database. Measured against a
 * service the test serves itself, which answers an unexpected failure as
 * C8.3 requires and whose sign-in needs the database: once the database is
 * stopped, its declaration answers 401, as a service that resolves its caller
 * in the database does, and its answer to the unexpected failure is the one
 * the probe checks after the stop.
 */
class UnexpectedFailureOrderTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String ADDRESS = "stub://visible/notes/n1";

    private final AtomicBoolean stopped = new AtomicBoolean();
    private final AtomicInteger declarationsBeforeStop = new AtomicInteger();
    private final AtomicInteger declarationsAfterStop = new AtomicInteger();
    private final List<String> log = new CopyOnWriteArrayList<>();
    private HttpServer server;

    @BeforeEach
    void serve() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/realms/", exchange -> answer(exchange, 200, Map.of("access_token", "h.e30.s")));
        server.createContext("/api/declaration", exchange -> {
            if (stopped.get()) {
                declarationsAfterStop.incrementAndGet();
                answer(exchange, 401, null);
            } else {
                declarationsBeforeStop.incrementAndGet();
                answer(exchange, 200, Map.of("scheme", "stub",
                    "calls", List.of(Map.of("identity", "read_note", "rest_name", "note.read"))));
            }
        });
        server.createContext("/api/visible/", exchange -> {
            String reference = failure();
            answer(exchange, 500, Map.of("reason", "UNEXPECTED_FAILURE",
                "data", Map.of("attempted", "note.read", "reference", reference)));
        });
        server.createContext("/mcp", exchange -> {
            JsonNode call = JSON.readTree(exchange.getRequestBody());
            Map<String, Object> structured = call.at("/params/name").asText().equals("create_note")
                ? Map.of("address", ADDRESS)
                : Map.of("reason", "UNEXPECTED_FAILURE", "data", Map.of("reference", failure()));
            answer(exchange, 200, Map.of("jsonrpc", "2.0", "id", call.get("id").asLong(), "result",
                Map.of("isError", structured.containsKey("reason"), "structuredContent", structured,
                    "content", List.of(Map.of("type", "text", "text", JSON.writeValueAsString(structured))))));
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void the_declaration_is_read_before_the_database_is_stopped() throws Exception {
        URI base = URI.create("http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort());
        GuardProfile profile = new GuardProfile(ProfileKind.SERVICE, "stub", "ai.kumbuka.stub", List.of(), Map.of());

        new UnexpectedFailureProbe().a_failure_below_the_surface_answers_unexpected_failure_with_a_logged_reference(
            profile, TestServices.isolated(profile, fixture(), base, () -> String.join("\n", log),
                () -> stopped.set(true)));

        assertThat(stopped).as("the probe stopped the database").isTrue();
        assertThat(declarationsBeforeStop).as("the declaration read before the stop").hasValueGreaterThan(0);
        assertThat(declarationsAfterStop).as("the declaration read after the stop").hasValue(0);
    }

    /** One failure below the surface: a fresh reference, logged once at ERROR with the class name alone. */
    private String failure() {
        String reference = UUID.randomUUID().toString();
        log.add("06:19:34 ERROR [ai.st.PlatformLog] (executor-thread-1) unexpected failure " + reference
            + ": org.postgresql.util.PSQLException");
        return reference;
    }

    private static ProbeFixture fixture() throws IOException {
        return new ProbeFixture("stub", new ProbeFixture.Scopes("visible", "invisible"),
            new ProbeFixture.Addresses("stub://visible/notes/absent", "stub://invisible/notes/n2"),
            new ProbeFixture.Database(List.of(), List.of()),
            Map.of(Role.CREATE, new ProbeFixture.Call(
                    new ProbeFixture.Rest("POST", "/api/{scope}/notes", Map.of(), Optional.empty()),
                    new ProbeFixture.Mcp("create_note", JSON.readTree("{\"scope\":\"{scope}\",\"body\":\"{unique}\"}"))),
                Role.READ, new ProbeFixture.Call(
                    new ProbeFixture.Rest("GET", "{path}", Map.of(), Optional.empty()),
                    new ProbeFixture.Mcp("read_note", JSON.readTree("{\"address\":\"{address}\"}")))));
    }

    private static void answer(HttpExchange exchange, int status, Object body) throws IOException {
        byte[] bytes = body == null ? new byte[0] : JSON.writeValueAsBytes(body);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
        exchange.close();
    }
}
