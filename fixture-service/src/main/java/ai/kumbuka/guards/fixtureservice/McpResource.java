/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import com.fasterxml.jackson.core.JsonProcessingException;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The MCP adapter of the fixture service, written by hand (C4.1): JSON-RPC 2.0
 * at {@code POST /mcp}, protocol {@code 2025-06-18}, the methods
 * {@code initialize}, {@code ping}, {@code tools/list} and {@code tools/call}.
 */
@Path("/mcp")
public class McpResource {

    static final String PROTOCOL = "2025-06-18";

    private final Surface surface;
    private final SecurityIdentity identity;
    private final String version;

    public McpResource(Surface surface, SecurityIdentity identity,
                       @ConfigProperty(name = "quarkus.application.version") String version) {
        this.surface = surface;
        this.identity = identity;
        this.version = version;
    }

    @POST
    @Consumes(MediaType.WILDCARD)
    public Response post(@Context HttpHeaders headers, String body) {
        String requestId = Wire.requestId(headers.getHeaderString(Wire.REQUEST_ID), surface.defect());
        try {
            if (identity.isAnonymous()) {
                return Response.status(401).header("WWW-Authenticate", "Bearer").header(Wire.REQUEST_ID, requestId)
                    .build();
            }
            return rpc(body, requestId);
        } finally {
            Wire.endOfCall();
        }
    }

    @SuppressWarnings("unchecked")
    private Response rpc(String body, String requestId) {
        Object parsed;
        try {
            parsed = Wire.JSON.readValue(body == null ? "" : body, Object.class);
        } catch (JsonProcessingException e) {
            return json(error(null, -32700, "The request is no JSON.", null), requestId);
        }
        if (!(parsed instanceof Map<?, ?> map) || !(map.get("method") instanceof String method)) {
            Object id = parsed instanceof Map<?, ?> m ? m.get("id") : null;
            return json(error(id, -32600, "The request is no JSON-RPC request.", null), requestId);
        }
        Map<String, Object> request = (Map<String, Object>) map;
        if (!request.containsKey("id")) {
            return Response.status(202).header(Wire.REQUEST_ID, requestId).build();
        }
        Object id = request.get("id");
        Map<String, Object> params = request.get("params") instanceof Map<?, ?> p
            ? (Map<String, Object>) p : Map.of();
        return switch (method) {
            case "initialize" -> json(result(id, initialize()), requestId);
            case "ping" -> json(result(id, Map.of()), requestId);
            case "tools/list" -> json(result(id, Map.of("tools", Declaration.tools())), requestId);
            case "tools/call" -> json(call(id, params), requestId);
            default -> json(error(id, -32601, "The method is not served by this service.", null), requestId);
        };
    }

    private Map<String, Object> initialize() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("protocolVersion", PROTOCOL);
        result.put("capabilities", Map.of("tools", Map.of()));
        result.put("serverInfo", Map.of("name", Surface.SERVICE, "version", version));
        return result;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> call(Object id, Map<String, Object> params) {
        Optional<Surface.Verb> verb = params.get("name") instanceof String name ? Surface.Verb.named(name)
            : Optional.empty();
        if (verb.isEmpty()) {
            List<String> accepts = Declaration.tools().stream().map(t -> (String) t.get("name")).toList();
            if (surface.defect() == Defect.MCP_PROTOCOL) {
                return error(id, -32602, "Unknown tool " + params.get("name") + ".", null);
            }
            return error(id, -32602, "The tool is not served by this service.", Map.of("accepts", accepts));
        }
        String tool = verb.get().tool();
        Surface.Caller caller = new Surface.Caller(identity.getPrincipal().getName(), true);
        Map<String, Object> arguments = params.get("arguments") instanceof Map<?, ?> a
            ? new LinkedHashMap<>((Map<String, Object>) a) : new LinkedHashMap<>();
        try {
            if (params.containsKey("arguments") && params.get("arguments") != null
                    && !(params.get("arguments") instanceof Map<?, ?>)) {
                throw Refused.of(Code.PAYLOAD_MALFORMED);
            }
            return result(id, tool(surface.call(verb.get(), arguments, caller), false));
        } catch (Refused refused) {
            return result(id, tool(Wire.envelope(refused, tool), true));
        } catch (RuntimeException failure) {
            return result(id, tool(Wire.unexpected(failure, tool, surface.defect()), true));
        }
    }

    private static Map<String, Object> tool(Map<String, Object> structured, boolean error) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("content", List.of(Map.of("type", "text", "text", Wire.write(structured))));
        result.put("structuredContent", structured);
        result.put("isError", error);
        return result;
    }

    private static Map<String, Object> result(Object id, Object result) {
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("jsonrpc", "2.0");
        envelope.put("id", id);
        envelope.put("result", result);
        return envelope;
    }

    private static Map<String, Object> error(Object id, int code, String message, Map<String, Object> data) {
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("code", code);
        error.put("message", message);
        if (data != null) {
            error.put("data", data);
        }
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("jsonrpc", "2.0");
        envelope.put("id", id);
        envelope.put("error", error);
        return envelope;
    }

    private static Response json(Map<String, Object> envelope, String requestId) {
        return Response.ok(Wire.write(envelope), MediaType.APPLICATION_JSON).header(Wire.REQUEST_ID, requestId)
            .build();
    }
}
