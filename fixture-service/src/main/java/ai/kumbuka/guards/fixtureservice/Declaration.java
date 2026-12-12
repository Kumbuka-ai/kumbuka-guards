/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The declaration of the fixture service (C5.3, C5.4) and the tool list built
 * from it (C4.2, C4.7). Built once; the version is a hash over the document
 * with its keys in order.
 */
public final class Declaration {

    private static final Map<String, Object> DOCUMENT = build();

    private Declaration() {
    }

    /** The declaration as served. */
    public static Map<String, Object> document() {
        return DOCUMENT;
    }

    /** Its version, {@code sha256:} and the hex digest. */
    public static String version() {
        return (String) DOCUMENT.get("version");
    }

    /** The tools of tools/list, one per call, in the order of the declaration. */
    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> tools() {
        List<Map<String, Object>> tools = new ArrayList<>();
        for (Map<String, Object> call : (List<Map<String, Object>>) DOCUMENT.get("calls")) {
            Map<String, Object> tool = new LinkedHashMap<>();
            tool.put("name", call.get("identity"));
            tool.put("description", call.get("description"));
            tool.put("inputSchema", schema((List<Map<String, Object>>) call.get("arguments")));
            tools.add(tool);
        }
        return tools;
    }

    private static Map<String, Object> schema(List<Map<String, Object>> arguments) {
        Map<String, Object> top = new LinkedHashMap<>();
        List<String> required = new ArrayList<>();
        Map<String, Object> fields = new LinkedHashMap<>();
        List<String> requiredFields = new ArrayList<>();
        for (Map<String, Object> argument : arguments) {
            Map<String, Object> property = new LinkedHashMap<>();
            property.put("type", argument.get("type"));
            property.put("description", argument.get("description"));
            if (argument.get("values") != null) {
                property.put("enum", argument.get("values"));
            }
            boolean underFields = "FIELDS".equals(argument.get("placement"));
            (underFields ? fields : top).put((String) argument.get("name"), property);
            if (Boolean.TRUE.equals(argument.get("required"))) {
                (underFields ? requiredFields : required).add((String) argument.get("name"));
            }
        }
        if (!fields.isEmpty()) {
            Map<String, Object> object = closed(fields, requiredFields);
            object.put("description", "The fields of the note.");
            top.put("fields", object);
            if (!requiredFields.isEmpty()) {
                required.add("fields");
            }
        }
        return closed(top, required);
    }

    private static Map<String, Object> closed(Map<String, Object> properties, List<String> required) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", required);
        schema.put("additionalProperties", false);
        return schema;
    }

    private static Map<String, Object> build() {
        Map<String, Object> document = new LinkedHashMap<>();
        document.put("shape_version", "3");
        document.put("service", Surface.SERVICE);
        document.put("scheme", Surface.SERVICE);
        document.put("address_form", "fixture://<scope>/note/<id>");
        document.put("effect_classes", List.of("ITEM_CREATE", "ITEM_READ", "ITEM_UPDATE", "ITEM_DELETE",
            "COLLECTION_READ"));
        document.put("rule_carrying", List.of());
        List<Code> objectCodes = List.of(Code.ARGUMENT_UNKNOWN, Code.ARGUMENT_MISSING, Code.ARGUMENT_INVALID,
            Code.ADDRESS_MALFORMED, Code.NOT_FOUND, Code.UNEXPECTED_FAILURE);
        document.put("calls", List.of(
            call(Surface.Verb.CREATE, "ITEM_CREATE", "Lays down a note in a scope.", List.of(
                argument("scope", "string", true, "The scope the note is laid down in."),
                selector(),
                argument("idempotency_key", "string", false,
                    "A key that makes a repeat of the call answer its first result; left out or sent as null, "
                        + "the call is not repeatable."),
                field("title", true, "The title of the note."),
                field("body", false, "The body of the note; left out or sent as null, the note has none.")),
                codes(objectCodes, Code.IDEMPOTENCY_KEY_REUSED, Code.ROLE_INSUFFICIENT, Code.SCOPE_READ_ONLY,
                    Code.SCOPE_LOCKED)),
            call(Surface.Verb.READ, "ITEM_READ", "Reads one note by its address.", List.of(
                argument("address", "string", true, "The address of the note.")), codes(objectCodes)),
            call(Surface.Verb.UPDATE, "ITEM_UPDATE", "Changes the title or the body of a note.", List.of(
                argument("address", "string", true, "The address of the note."),
                argument("conflict_token", "string", false,
                    "The conflict token of the note as last read; the call is refused without it."),
                field("title", false, "The new title; left out or sent as null, the title stays as it is."),
                field("body", false, "The new body; left out or sent as null, the body stays as it is.")),
                codes(objectCodes, Code.CONFLICT_TOKEN_MISSING, Code.CONFLICT_TOKEN_STALE, Code.ROLE_INSUFFICIENT,
                    Code.SCOPE_READ_ONLY, Code.SCOPE_LOCKED)),
            call(Surface.Verb.QUERY, "COLLECTION_READ", "Lists the notes of a scope, a page at a time.", List.of(
                argument("scope", "string", true, "The scope whose notes are listed."),
                optionalSelector(),
                pageSize(),
                argument("after", "string", false,
                    "The cursor of the page before; left out or sent as null, the first page.")),
                codes(objectCodes, Code.PAGE_SIZE_REJECTED, Code.CURSOR_FOREIGN, Code.CURSOR_MALFORMED)),
            call(Surface.Verb.WITHDRAW, "ITEM_DELETE", "Removes a note.", List.of(
                argument("address", "string", true, "The address of the note."),
                argument("conflict_token", "string", false,
                    "The conflict token of the note as last read; the call is refused without it.")),
                codes(objectCodes, Code.CONFLICT_TOKEN_MISSING, Code.CONFLICT_TOKEN_STALE, Code.ROLE_INSUFFICIENT,
                    Code.SCOPE_READ_ONLY, Code.SCOPE_LOCKED))));
        List<Map<String, Object>> reasons = new ArrayList<>();
        for (Code code : Code.values()) {
            Map<String, Object> reason = new LinkedHashMap<>();
            reason.put("reason", code.name());
            reason.put("message_pattern", code.message());
            reason.put("messages", List.of(Map.of("key", code.name().toLowerCase(java.util.Locale.ROOT),
                "template", code.message())));
            reason.put("remedy", code.remedy());
            reasons.add(reason);
        }
        document.put("reasons", reasons);
        Map<String, Object> versioned = new LinkedHashMap<>();
        versioned.put("version", "sha256:" + digest(document));
        versioned.putAll(document);
        return versioned;
    }

    private static List<String> codes(List<Code> common, Code... more) {
        List<String> codes = new ArrayList<>(common.stream().map(Enum::name).toList());
        for (Code code : more) {
            codes.add(code.name());
        }
        return codes;
    }

    private static Map<String, Object> call(Surface.Verb verb, String effect, String description,
                                            List<Map<String, Object>> arguments, List<String> refusals) {
        Map<String, Object> call = new LinkedHashMap<>();
        call.put("identity", verb.tool());
        call.put("call", verb.tool());
        call.put("rest_name", verb.rest());
        call.put("effect_class", effect);
        call.put("description", description);
        call.put("arguments", arguments);
        call.put("answer", Map.of("shape", verb == Surface.Verb.QUERY ? "page" : "object"));
        call.put("refusals", refusals);
        return call;
    }

    private static Map<String, Object> argument(String name, String type, boolean required, String description) {
        Map<String, Object> argument = new LinkedHashMap<>();
        argument.put("name", name);
        argument.put("type", type);
        argument.put("required", required);
        argument.put("placement", "TOP");
        argument.put("description", description);
        return argument;
    }

    private static Map<String, Object> selector() {
        Map<String, Object> argument = argument("selector", "string", true, "The kind of object: a note.");
        argument.put("values", List.of(Surface.SELECTOR));
        argument.put("value_descriptions", List.of(Map.of("value", Surface.SELECTOR, "description", "A note.")));
        return argument;
    }

    private static Map<String, Object> optionalSelector() {
        Map<String, Object> argument = selector();
        argument.put("required", false);
        argument.put("description", "The kind of object; left out or sent as null, every kind.");
        return argument;
    }

    private static Map<String, Object> pageSize() {
        Map<String, Object> argument = argument("page_size", "integer", false,
            "How many notes a page holds; left out or sent as null, 50.");
        argument.put("default", 50);
        argument.put("minimum", 1);
        argument.put("maximum", 200);
        return argument;
    }

    private static Map<String, Object> field(String name, boolean required, String description) {
        Map<String, Object> argument = argument(name, "string", required, description);
        argument.put("placement", "FIELDS");
        return argument;
    }

    private static String digest(Map<String, Object> document) {
        try {
            byte[] canonical = new ObjectMapper().configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true)
                .writeValueAsBytes(document);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canonical));
        } catch (JsonProcessingException | NoSuchAlgorithmException e) {
            throw new IllegalStateException("the declaration cannot be hashed", e);
        }
    }

    /** The document as JSON text, as the route serves it. */
    public static String text() {
        try {
            return new ObjectMapper().writeValueAsString(DOCUMENT);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    static byte[] bytes() {
        return text().getBytes(StandardCharsets.UTF_8);
    }
}
