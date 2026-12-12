/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Calls the service under test from outside, as one identity of the kit realm
 * or as nobody: over REST, and over MCP as an MCP client does, JSON-RPC 2.0 at
 * {@code POST /mcp}. It builds the requests and knows no expected value.
 */
public final class Caller {

    static final HttpClient HTTP = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
        .connectTimeout(Duration.ofSeconds(10)).build();

    private static final AtomicLong IDS = new AtomicLong(1);

    private final URI base;
    private final String token;

    Caller(URI base, String token) {
        this.base = base;
        this.token = token;
    }

    /** A REST request to {@code path}, which the probe completes and sends. */
    public Request request(String method, String path) {
        return new Request(method, path);
    }

    /** {@code GET path}. */
    public Answer get(String path) {
        return request("GET", path).send();
    }

    /** One JSON-RPC request at {@code POST /mcp}; {@code params} left out where null. */
    public Answer rpc(String method, Map<String, Object> params) {
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("jsonrpc", "2.0");
        envelope.put("id", IDS.getAndIncrement());
        envelope.put("method", method);
        if (params != null) {
            envelope.put("params", params);
        }
        return request("POST", "/mcp").json(envelope).send();
    }

    /** One {@code tools/call} of {@code tool} with {@code arguments}. */
    public McpResult tool(String tool, Map<String, Object> arguments) {
        Answer answer = rpc("tools/call", Json.object("name", tool, "arguments", arguments));
        return new McpResult(answer);
    }

    /** A request under construction. */
    public final class Request {

        private final String method;
        private final String path;
        private final Map<String, String> query = new LinkedHashMap<>();
        private final List<String[]> headers = new ArrayList<>();
        private String body;

        private Request(String method, String path) {
            this.method = method;
            this.path = path;
        }

        public Request query(String name, Object value) {
            query.put(name, String.valueOf(value));
            return this;
        }

        public Request queries(Map<String, String> parameters) {
            query.putAll(parameters);
            return this;
        }

        /** Adds a header; called twice with one name, the header is sent twice. */
        public Request header(String name, String value) {
            headers.add(new String[] {name, value});
            return this;
        }

        /** The body as JSON, with the content type of JSON. */
        public Request json(Object value) {
            return body(Json.write(value));
        }

        /** The body as it is, with the content type of JSON. */
        public Request body(String text) {
            this.body = text;
            return this;
        }

        public Answer send() {
            StringBuilder uri = new StringBuilder(base.toString()).append(path.replace(" ", "%20"));
            String separator = path.contains("?") ? "&" : "?";
            for (Map.Entry<String, String> parameter : query.entrySet()) {
                uri.append(separator).append(encode(parameter.getKey())).append('=')
                    .append(encode(parameter.getValue()));
                separator = "&";
            }
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(uri.toString()))
                .timeout(Duration.ofSeconds(60))
                .header("Accept", "application/json, text/event-stream");
            if (token != null) {
                request.header("Authorization", "Bearer " + token);
            }
            for (String[] header : headers) {
                request.header(header[0], header[1]);
            }
            if (body != null) {
                request.header("Content-Type", "application/json");
                request.method(method, HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
            } else if (method.equals("GET") || method.equals("DELETE")) {
                request.method(method, HttpRequest.BodyPublishers.noBody());
            } else {
                request.method(method, HttpRequest.BodyPublishers.noBody());
            }
            try {
                HttpResponse<String> response = HTTP.send(request.build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                return new Answer(response.statusCode(), response.headers().map(), response.body());
            } catch (IOException e) {
                throw new UncheckedIOException(method + " " + path + " did not answer: " + e.getMessage(), e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(method + " " + path + " was interrupted", e);
            }
        }
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
