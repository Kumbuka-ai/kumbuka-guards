/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.declaration;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The shape of a service declaration, checked against the schema the kit
 * holds (C5.3, C5.4, C5.5, C5.8).
 *
 * <p>The schema is {@code declaration-shape.schema.json} beside this class,
 * written from the contract and from nothing a service produces. It closes
 * every level the contract enumerates, so a member the contract does not name
 * is reported as much as one it requires and that is missing. Beside the
 * members C5.3 enumerates, the top level admits two optional ones, each checked
 * in its shape where a build names it: {@code permissions} and
 * {@code value_forms}; an empty list of either is reported, since a build that
 * names none leaves the member out. The validator
 * reads the keywords the schema uses and no others -- {@code type},
 * {@code required}, {@code properties}, {@code additionalProperties},
 * {@code items}, {@code minItems}, {@code enum}, {@code const}, {@code pattern}
 * -- and refuses a schema that uses another, so the schema cannot say more than
 * is checked.
 *
 * <p>Beyond the schema, five rules are checked here: no member on any level
 * carries {@code null} (a member without a value is left out); an argument's
 * {@code default} is a value of the argument's own type, never its text; where
 * an argument has {@code values}, {@code value_descriptions} names each of them
 * in the same order (C5.4); the values of the argument that carries a selector
 * are written with hyphens (C5.4, C7.6); and a reason's
 * {@code message_pattern} is the template of its first message, alone (C5.3).
 *
 * <p>Public, so that a black-box probe that reads the declaration from
 * {@code GET /api/declaration} checks it with the same expectation.
 */
public final class DeclarationShape {

    private static final ObjectMapper JSON = new ObjectMapper();

    private static final List<String> KEYWORDS = List.of("$comment", "type", "required", "properties",
        "additionalProperties", "items", "minItems", "enum", "const", "pattern");

    private static final String SELECTOR = "selector";

    private static final Pattern HYPHENATED = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");

    private DeclarationShape() {
    }

    /** The violations of one declaration, each with its JSON path; empty where it conforms. */
    public static List<String> violations(Map<String, Object> declaration) {
        List<String> found = new ArrayList<>();
        nulls(declaration, "$", found);
        check(schema(), declaration, "$", found);
        arguments(declaration, found);
        reasons(declaration, found);
        return found;
    }

    /** The declaration in the JSON file {@code file}. */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> read(Path file) {
        try {
            return JSON.readValue(file.toFile(), Map.class);
        } catch (IOException e) {
            throw new UncheckedIOException("the declaration " + file + " is no JSON object: " + e.getMessage(), e);
        }
    }

    @SuppressWarnings("unchecked")
    private static void check(Map<String, Object> schema, Object value, String path, List<String> found) {
        for (String keyword : schema.keySet()) {
            if (!KEYWORDS.contains(keyword) && !keyword.equals("default")) {
                throw new IllegalStateException("the schema uses '" + keyword + "', which this check does not read");
            }
        }
        if (value == null) {
            return;
        }
        Object type = schema.get("type");
        if (type != null && !typeOf(value).equals(type)) {
            found.add(path + ": " + typeOf(value) + " where the schema says " + type);
            return;
        }
        if (schema.get("enum") instanceof List<?> allowed && !allowed.contains(value)) {
            found.add(path + ": '" + value + "' is not one of " + allowed);
        }
        if (schema.containsKey("const") && !schema.get("const").equals(value)) {
            found.add(path + ": '" + value + "' is not '" + schema.get("const") + "'");
        }
        if (schema.get("pattern") instanceof String pattern && value instanceof String text
                && !Pattern.compile(pattern).matcher(text).find()) {
            found.add(path + ": '" + text + "' does not match " + pattern);
        }
        if (value instanceof Map<?, ?> object) {
            Map<String, Object> members = (Map<String, Object>) object;
            for (Object required : (List<Object>) schema.getOrDefault("required", List.of())) {
                if (!members.containsKey(required)) {
                    found.add(path + ": missing '" + required + "'");
                }
            }
            Map<String, Object> properties = (Map<String, Object>) schema.getOrDefault("properties", Map.of());
            for (Map.Entry<String, Object> member : members.entrySet()) {
                Object declared = properties.get(member.getKey());
                if (declared != null) {
                    check((Map<String, Object>) declared, member.getValue(), path + "." + member.getKey(), found);
                } else if (Boolean.FALSE.equals(schema.get("additionalProperties"))) {
                    found.add(path + ": '" + member.getKey() + "' is not a member of this level");
                }
            }
        }
        if (value instanceof List<?> list) {
            if (schema.get("minItems") instanceof Number min && list.size() < min.intValue()) {
                found.add(path + ": fewer than " + min + " items");
            }
            if (schema.get("items") instanceof Map<?, ?> items) {
                for (int i = 0; i < list.size(); i++) {
                    check((Map<String, Object>) items, list.get(i), path + "[" + i + "]", found);
                }
            }
        }
    }

    private static void nulls(Object value, String path, List<String> found) {
        if (value instanceof Map<?, ?> object) {
            object.forEach((name, member) -> {
                if (member == null) {
                    found.add(path + "." + name + ": null; a member without a value is left out");
                } else {
                    nulls(member, path + "." + name, found);
                }
            });
        } else if (value instanceof List<?> list) {
            for (int i = 0; i < list.size(); i++) {
                nulls(list.get(i), path + "[" + i + "]", found);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static void arguments(Map<String, Object> declaration, List<String> found) {
        if (!(declaration.get("calls") instanceof List<?> calls)) {
            return;
        }
        for (int c = 0; c < calls.size(); c++) {
            if (calls.get(c) instanceof Map<?, ?> call && call.get("arguments") instanceof List<?> arguments) {
                for (int a = 0; a < arguments.size(); a++) {
                    if (arguments.get(a) instanceof Map<?, ?> argument) {
                        argument((Map<String, Object>) argument, "$.calls[" + c + "].arguments[" + a + "]", found);
                    }
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static void argument(Map<String, Object> argument, String path, List<String> found) {
        if (argument.get("default") != null && argument.get("type") instanceof String type
                && !typeOf(argument.get("default")).equals(type)) {
            found.add(path + ".default: a " + typeOf(argument.get("default")) + " where the argument is " + type);
        }
        if (argument.get("values") instanceof List<?> values) {
            List<Object> described = new ArrayList<>();
            if (argument.get("value_descriptions") instanceof List<?> descriptions) {
                descriptions.forEach(d -> described.add(d instanceof Map<?, ?> m ? m.get("value") : null));
            }
            if (!described.equals(values)) {
                found.add(path + ".value_descriptions: describes " + described + " where the values are " + values
                    + "; one description per value, in the same order");
            }
            if (SELECTOR.equals(argument.get("name"))) {
                for (int v = 0; v < values.size(); v++) {
                    if (values.get(v) instanceof String value && !HYPHENATED.matcher(value).matches()) {
                        found.add(path + ".values[" + v + "]: the selector '" + value + "' is not written with "
                            + "hyphens");
                    }
                }
            }
        }
        if (argument.get("items") instanceof List<?> members) {
            for (int i = 0; i < members.size(); i++) {
                if (members.get(i) instanceof Map<?, ?> member) {
                    argument((Map<String, Object>) member, path + ".items[" + i + "]", found);
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static void reasons(Map<String, Object> declaration, List<String> found) {
        if (!(declaration.get("reasons") instanceof List<?> reasons)) {
            return;
        }
        for (int r = 0; r < reasons.size(); r++) {
            if (reasons.get(r) instanceof Map<?, ?> reason
                    && reason.get("messages") instanceof List<?> messages && !messages.isEmpty()
                    && messages.get(0) instanceof Map<?, ?> first
                    && reason.get("message_pattern") != null
                    && !reason.get("message_pattern").equals(first.get("template"))) {
                found.add("$.reasons[" + r + "].message_pattern: not the template of the first message alone");
            }
        }
    }

    private static String typeOf(Object value) {
        return switch (value) {
            case null -> "null";
            case Map<?, ?> ignored -> "object";
            case List<?> ignored -> "array";
            case String ignored -> "string";
            case Boolean ignored -> "boolean";
            case Integer ignored -> "integer";
            case Long ignored -> "integer";
            case java.math.BigInteger ignored -> "integer";
            case Number ignored -> "number";
            default -> value.getClass().getSimpleName();
        };
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> schema() {
        try (InputStream in = DeclarationShape.class.getResourceAsStream("declaration-shape.schema.json")) {
            if (in == null) {
                throw new IllegalStateException("the schema declaration-shape.schema.json is not beside "
                    + DeclarationShape.class.getName());
            }
            return JSON.readValue(in, Map.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
