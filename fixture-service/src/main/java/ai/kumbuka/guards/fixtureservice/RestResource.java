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
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The REST surface of the fixture service: every route under {@code /api},
 * read by hand so that the order of C14.5 and C1.3 -- authentication, the
 * header, the route, the address, the arguments, the scope -- is the order
 * this class keeps.
 */
@Path("/api")
public class RestResource {

    private static final String SURFACE = "Kumbuka-Surface";

    private final Surface surface;
    private final SecurityIdentity identity;
    private final Store store;

    public RestResource(Surface surface, SecurityIdentity identity, Store store) {
        this.surface = surface;
        this.identity = identity;
        this.store = store;
    }

    @GET
    @Path("{path: .*}")
    public Response get(@PathParam("path") String path, @Context HttpHeaders headers, @Context UriInfo uri) {
        return handle("GET", path, headers, uri, null);
    }

    @POST
    @Path("{path: .*}")
    @Consumes(MediaType.WILDCARD)
    public Response post(@PathParam("path") String path, @Context HttpHeaders headers, @Context UriInfo uri,
                         String body) {
        return handle("POST", path, headers, uri, body);
    }

    @PATCH
    @Path("{path: .*}")
    @Consumes(MediaType.WILDCARD)
    public Response patch(@PathParam("path") String path, @Context HttpHeaders headers, @Context UriInfo uri,
                          String body) {
        return handle("PATCH", path, headers, uri, body);
    }

    @PUT
    @Path("{path: .*}")
    @Consumes(MediaType.WILDCARD)
    public Response put(@PathParam("path") String path, @Context HttpHeaders headers, @Context UriInfo uri,
                        String body) {
        return handle("PUT", path, headers, uri, body);
    }

    @DELETE
    @Path("{path: .*}")
    public Response delete(@PathParam("path") String path, @Context HttpHeaders headers, @Context UriInfo uri) {
        return handle("DELETE", path, headers, uri, null);
    }

    /** One route: the verb it carries for a method, and the verbs carried at its address. */
    private record Route(Surface.Verb verb, List<Surface.Verb> carried, String scope, String id) {
    }

    private Response handle(String method, String path, HttpHeaders headers, UriInfo uri, String body) {
        String requestId = Wire.requestId(headers.getHeaderString(Wire.REQUEST_ID), surface.defect());
        try {
            if (identity.isAnonymous() && !(surface.defect() == Defect.WHOAMI_OPEN && path.equals("whoami"))) {
                return Response.status(401).header("WWW-Authenticate", "Bearer").header(Wire.REQUEST_ID, requestId)
                    .build();
            }
            boolean assistant;
            try {
                assistant = assistant(headers);
            } catch (Refused refused) {
                return answer(refused.code().status(), Wire.envelope(refused, null), requestId, null);
            }
            Surface.Caller caller = new Surface.Caller(identity.isAnonymous() ? "" : identity.getPrincipal().getName(),
                assistant);
            return route(method, path, headers, uri, body, caller, requestId);
        } finally {
            Wire.endOfCall();
        }
    }

    private boolean assistant(HttpHeaders headers) {
        List<String> values = new ArrayList<>();
        for (String value : Optional.ofNullable(headers.getRequestHeader(SURFACE)).orElse(List.of())) {
            for (String part : value.split(",", -1)) {
                values.add(part.strip());
            }
        }
        if (values.isEmpty()) {
            return false;
        }
        if (values.size() == 1 && values.get(0).equals("assistant")) {
            return true;
        }
        if (surface.defect() == Defect.SURFACE_HEADER) {
            return false;
        }
        throw Refused.beforeTheRoute(Code.HEADER_INVALID);
    }

    private Response route(String method, String path, HttpHeaders headers, UriInfo uri, String body,
                           Surface.Caller caller, String requestId) {
        String[] segments = path.isEmpty() ? new String[0] : path.split("/", -1);
        if (segments.length == 1 && segments[0].equals("declaration") && method.equals("GET")) {
            String etag = surface.defect() == Defect.DECLARATION_ETAG
                ? "\"sha256:" + "0".repeat(64) + "\"" : "\"" + Declaration.version() + "\"";
            return Response.ok(Declaration.text(), MediaType.APPLICATION_JSON).header("ETag", etag)
                .header(Wire.REQUEST_ID, requestId).build();
        }
        if (segments.length == 1 && segments[0].equals("whoami") && method.equals("GET")) {
            Map<String, Object> whoami = new LinkedHashMap<>();
            whoami.put("subject", identity.isAnonymous() ? "anonymous" : identity.getPrincipal().getName());
            whoami.put("tenant", store.tenant().toString());
            return answer(200, whoami, requestId, null);
        }
        if (segments.length >= 1 && (segments[0].equals("declaration") || segments[0].equals("whoami"))) {
            Refused refused = segments.length == 1
                ? Refused.beforeTheRoute(Code.VERB_NOT_CARRIED, "accepts", List.of())
                : Refused.beforeTheRoute(Code.ADDRESS_MALFORMED, "offenders", List.of("scope"));
            return answer(refused.code().status(), Wire.envelope(refused, null), requestId,
                segments.length == 1 ? "GET" : null);
        }
        Optional<Route> found = route(method, segments);
        if (found.isEmpty()) {
            return answer(404, Wire.envelope(Refused.of(Code.NOT_FOUND), null), requestId, null);
        }
        Route route = found.get();
        if (route.verb() == null) {
            String allow = allow(route.carried());
            Refused refused = Refused.of(Code.VERB_NOT_CARRIED, "accepts",
                route.carried().stream().map(caller::name).toList());
            return answer(405, Wire.envelope(refused, null), requestId, allow);
        }
        String attempted = caller.name(route.verb());
        try {
            Map<String, Object> arguments = arguments(route, headers, uri, body);
            Map<String, Object> result = surface.call(route.verb(), arguments, caller);
            int status = route.verb() == Surface.Verb.CREATE ? 201 : 200;
            Response.ResponseBuilder answer = Response.status(status).entity(Wire.write(result))
                .type(MediaType.APPLICATION_JSON).header(Wire.REQUEST_ID, requestId);
            if (route.verb() != Surface.Verb.QUERY && route.verb() != Surface.Verb.WITHDRAW) {
                answer.header("ETag", "\"" + result.get("conflict_token") + "\"");
            }
            return answer.build();
        } catch (Refused refused) {
            return answer(refused.code().status(), Wire.envelope(refused, attempted), requestId, null);
        } catch (RuntimeException failure) {
            return answer(500, Wire.unexpected(failure, attempted, surface.defect()), requestId, null);
        }
    }

    /** The route a method and a path stand for; empty where no route of the service is at the path. */
    private static Optional<Route> route(String method, String[] segments) {
        if (segments.length == 0 || segments.length > 3) {
            return Optional.empty();
        }
        String scope = segments[0];
        if (segments.length == 1) {
            List<Surface.Verb> carried = List.of(Surface.Verb.QUERY);
            return Optional.of(new Route(method.equals("GET") ? Surface.Verb.QUERY : null, carried, scope, null));
        }
        List<Surface.Verb> collection = List.of(Surface.Verb.CREATE, Surface.Verb.QUERY);
        if (segments.length == 2) {
            if (segments[1].contains(":")) {
                return Optional.of(new Route(null, collection, scope, null));
            }
            Surface.Verb verb = switch (method) {
                case "GET" -> Surface.Verb.QUERY;
                case "POST" -> Surface.Verb.CREATE;
                default -> null;
            };
            return Optional.of(new Route(verb, collection, scope, segments[1]));
        }
        List<Surface.Verb> object = List.of(Surface.Verb.READ, Surface.Verb.UPDATE, Surface.Verb.WITHDRAW);
        String last = segments[2];
        int colon = last.lastIndexOf(':');
        if (colon >= 0) {
            boolean withdraw = last.substring(colon + 1).equals("withdraw") && method.equals("POST");
            return Optional.of(new Route(withdraw ? Surface.Verb.WITHDRAW : null, object, scope,
                segments[1] + "/" + last.substring(0, colon)));
        }
        Surface.Verb verb = switch (method) {
            case "GET" -> Surface.Verb.READ;
            case "PATCH" -> Surface.Verb.UPDATE;
            default -> null;
        };
        return Optional.of(new Route(verb, object, scope, segments[1] + "/" + last));
    }

    private static String allow(List<Surface.Verb> carried) {
        List<String> methods = new ArrayList<>();
        for (Surface.Verb verb : carried) {
            String method = switch (verb) {
                case QUERY, READ -> "GET";
                case CREATE, WITHDRAW -> "POST";
                case UPDATE -> "PATCH";
            };
            if (!methods.contains(method)) {
                methods.add(method);
            }
        }
        return String.join(", ", methods);
    }

    /** The arguments of the call: the address from the path, the query, the body and the two headers. */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> arguments(Route route, HttpHeaders headers, UriInfo uri, String body) {
        Surface.Verb verb = route.verb();
        List<String> queryNames = verb == Surface.Verb.QUERY ? List.of("page_size", "after") : List.of();
        Map<String, Object> arguments = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> parameter : uri.getQueryParameters().entrySet()) {
            if (!queryNames.contains(parameter.getKey())) {
                throw Refused.of(Code.ARGUMENT_UNKNOWN, "accepts", verb.top());
            }
            String value = parameter.getValue().get(0);
            if (parameter.getKey().equals("page_size")) {
                try {
                    arguments.put("page_size", Integer.parseInt(value));
                } catch (NumberFormatException e) {
                    arguments.put("page_size", value);
                }
            } else {
                arguments.put(parameter.getKey(), value);
            }
        }
        if (verb == Surface.Verb.CREATE || verb == Surface.Verb.UPDATE
                || (verb == Surface.Verb.WITHDRAW && body != null && !body.isBlank())) {
            Map<String, Object> members;
            try {
                Object parsed = body == null || body.isBlank() ? Map.of() : Wire.JSON.readValue(body, Object.class);
                if (!(parsed instanceof Map<?, ?> map)) {
                    throw Refused.of(Code.PAYLOAD_MALFORMED);
                }
                members = (Map<String, Object>) map;
            } catch (JsonProcessingException e) {
                throw Refused.of(Code.PAYLOAD_MALFORMED);
            }
            for (Map.Entry<String, Object> member : members.entrySet()) {
                if (!member.getKey().equals("fields") || verb == Surface.Verb.WITHDRAW) {
                    if (member.getValue() != null) {
                        throw Refused.of(Code.ARGUMENT_UNKNOWN, "accepts", verb.top());
                    }
                    continue;
                }
                arguments.put("fields", member.getValue());
            }
        }
        switch (verb) {
            case CREATE -> {
                arguments.put("scope", route.scope());
                arguments.put("selector", route.id());
                arguments.put("idempotency_key", headers.getHeaderString("Idempotency-Key"));
            }
            case QUERY -> {
                arguments.put("scope", route.scope());
                if (route.id() != null) {
                    arguments.put("selector", route.id());
                }
            }
            default -> {
                arguments.put("address", Surface.SERVICE + "://" + route.scope() + "/" + route.id());
                if (verb != Surface.Verb.READ) {
                    arguments.put("conflict_token", token(headers.getHeaderString("If-Match")));
                }
            }
        }
        return arguments;
    }

    private static String token(String ifMatch) {
        if (ifMatch == null || ifMatch.isBlank()) {
            return null;
        }
        String token = ifMatch.strip();
        if (token.startsWith("W/")) {
            token = token.substring(2);
        }
        if (token.length() >= 2 && token.startsWith("\"") && token.endsWith("\"")) {
            token = token.substring(1, token.length() - 1);
        }
        return token;
    }

    private static Response answer(int status, Map<String, Object> body, String requestId, String allow) {
        Response.ResponseBuilder answer = Response.status(status).entity(Wire.write(body))
            .type(MediaType.APPLICATION_JSON).header(Wire.REQUEST_ID, requestId);
        if (allow != null) {
            answer.header("Allow", allow);
        }
        return answer.build();
    }
}
