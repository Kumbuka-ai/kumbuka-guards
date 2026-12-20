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
import ai.kumbuka.guards.probes.ServiceUnderTest;
import ai.kumbuka.guards.probes.TestServices;
import ai.kumbuka.guards.probes.WireRules;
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
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/**
 * Both probes that ask a path no route carries take its depth below an object
 * from {@code addresses.unrouted_depth} of the probe fixture. Measured against a
 * service the test serves itself whose addresses carry one level of objects
 * below an object: one segment below an object is a routed address whose read
 * lacks a required argument and answers {@code ARGUMENT_MISSING} 400, as C1.3
 * requires; two segments below, nothing is routed and both probes expect
 * {@code NOT_FOUND} 404 without {@code data} there (C8.3);
 * {@code NotFoundIdentityProbe} also expects that answer byte for byte the
 * answer of every other cause (C8.4).
 */
class UnroutedDepthTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String OBJECT = "stub://visible/notes/n1";
    private static final String ABSENT = "stub://visible/notes/absent";
    private static final String NOT_FOUND = "{\"reason\":\"NOT_FOUND\"}";

    private final List<String> gets = new CopyOnWriteArrayList<>();
    private HttpServer server;

    @BeforeEach
    void serve() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/realms/", exchange -> answer(exchange, 200,
            JSON.writeValueAsString(Map.of("access_token", "h.e30.s"))));
        server.createContext("/api/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            if (exchange.getRequestMethod().equals("GET")) {
                gets.add(path);
            }
            if (path.substring("/api/".length()).split("/").length == 4) {
                answer(exchange, 400, JSON.writeValueAsString(Map.of("reason", "ARGUMENT_MISSING",
                    "data", Map.of("offenders", List.of("include")))));
            } else {
                answer(exchange, 404, NOT_FOUND);
            }
        });
        server.createContext("/mcp", exchange -> {
            JsonNode call = JSON.readTree(exchange.getRequestBody());
            boolean create = call.at("/params/name").asText().equals("create_note");
            String text = create ? JSON.writeValueAsString(Map.of("address", OBJECT)) : NOT_FOUND;
            answer(exchange, 200, JSON.writeValueAsString(Map.of("jsonrpc", "2.0", "id", call.get("id").asLong(),
                "result", Map.of("isError", !create, "structuredContent", JSON.readValue(text, Map.class),
                    "content", List.of(Map.of("type", "text", "text", text))))));
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void check_order_asks_one_segment_below_an_object_where_the_fixture_names_no_depth() throws IOException {
        AssertionError red = checkOrder(new ProbeFixture.Addresses(ABSENT, "stub://invisible/notes/n2"));

        assertThat(below()).containsExactly("/api/visible/notes/n1/" + WireRules.MARK);
        assertThat(red).as("the routed address one segment below is reported").isNotNull()
            .hasMessageContaining("REST GET below an object: answered 400");
    }

    @Test
    void check_order_asks_the_depth_the_fixture_names() throws IOException {
        AssertionError red = checkOrder(new ProbeFixture.Addresses(ABSENT, "stub://invisible/notes/n2", 2));

        assertThat(below()).containsExactly("/api/visible/notes/n1/" + WireRules.MARK + "/" + WireRules.MARK);
        assertThat(red).as("the stub departs elsewhere; below the object it answers as due").isNotNull()
            .message().doesNotContain("REST GET below an object");
    }

    @Test
    void not_found_identity_asks_one_segment_below_the_absent_address_where_the_fixture_names_no_depth()
            throws IOException {
        AssertionError red = notFoundIdentity(new ProbeFixture.Addresses(ABSENT, "stub://invisible/notes/n2"));

        assertThat(below()).containsExactly("/api/visible/notes/absent/" + WireRules.MARK);
        assertThat(red).as("the routed address one segment below is reported").isNotNull()
            .hasMessageContaining("REST read of the unrouted address: answered 400");
    }

    @Test
    void not_found_identity_asks_the_depth_the_fixture_names_and_holds_the_same_bytes_there() throws IOException {
        AssertionError red = notFoundIdentity(new ProbeFixture.Addresses(ABSENT, "stub://invisible/notes/n2", 2));

        assertThat(below()).containsExactly("/api/visible/notes/absent/" + WireRules.MARK + "/" + WireRules.MARK);
        assertThat(red).as("every cause, the unrouted path two segments below included, answers the same bytes")
            .isNull();
    }

    private AssertionError checkOrder(ProbeFixture.Addresses addresses) throws IOException {
        ServiceUnderTest service = service(addresses);
        return catchThrowableOfType(AssertionError.class, () -> new CheckOrderConformanceProbe()
            .an_invisible_scope_answers_not_found_and_a_form_defect_answers_first(service.profile(), service));
    }

    private AssertionError notFoundIdentity(ProbeFixture.Addresses addresses) throws IOException {
        ServiceUnderTest service = service(addresses);
        return catchThrowableOfType(AssertionError.class, () -> new NotFoundIdentityProbe()
            .absent_invisible_and_unroutable_answer_the_same_bytes(service.profile(), service));
    }

    /** The paths the probe asked with GET below an object: those carrying the kit's marker as a segment. */
    private List<String> below() {
        return gets.stream().filter(path -> path.contains("/" + WireRules.MARK)).toList();
    }

    private ServiceUnderTest service(ProbeFixture.Addresses addresses) throws IOException {
        URI base = URI.create("http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort());
        GuardProfile profile = new GuardProfile(ProfileKind.SERVICE, "stub", "ai.kumbuka.stub", List.of(), Map.of());
        return TestServices.isolated(profile, fixture(addresses), base, () -> "", () -> { });
    }

    private static ProbeFixture fixture(ProbeFixture.Addresses addresses) throws IOException {
        return new ProbeFixture("stub", new ProbeFixture.Scopes("visible", "invisible"), addresses,
            new ProbeFixture.Database(List.of(), List.of()),
            Map.of(Role.CREATE, call("POST", "/api/{scope}/notes", "create_note", "{\"scope\":\"{scope}\"}"),
                Role.READ, call("GET", "{path}", "read_note", "{\"address\":\"{address}\"}"),
                Role.UPDATE, call("PATCH", "{path}", "update_note", "{\"address\":\"{address}\"}"),
                Role.LIST, call("GET", "/api/{scope}/notes", "list_notes", "{\"scope\":\"{scope}\"}")));
    }

    private static ProbeFixture.Call call(String method, String path, String tool, String arguments)
            throws IOException {
        return new ProbeFixture.Call(new ProbeFixture.Rest(method, path, Map.of(), Optional.empty()),
            new ProbeFixture.Mcp(tool, JSON.readTree(arguments)));
    }

    private static void answer(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
        exchange.close();
    }
}
