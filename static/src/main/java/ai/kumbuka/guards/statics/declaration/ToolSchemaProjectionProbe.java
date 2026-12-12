/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.declaration;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.SourceTree;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The tool schema is a projection of the declaration (C4.7): no tool schema
 * enumerates an argument's values and leaves out one the declaration declares
 * for it, and none enumerates a value the declaration does not declare.
 *
 * <p>For every argument the declaration declares with {@code values}, the
 * check finds the tool named by the call's {@code identity} (C4.2) and the
 * argument's property in its {@code inputSchema}, at the top level or under
 * {@code fields} as the argument's {@code placement} says. Where the property
 * carries an {@code enum} -- for an array, the {@code enum} of its
 * {@code items} -- it must hold every declared value and no other. A property
 * without one leaves the argument open, which C4.7 admits; a property that is
 * missing is reported, because a closed schema without it refuses every
 * declared value, and so is a call without a tool.
 *
 * <p>Both documents are files the build writes from the running application,
 * because both carry the texts of the message bundles:
 * {@code settings.SourceTree.declaration} (default
 * {@code target/declaration.json}) and {@code settings.SourceTree.tools}
 * (default {@code target/tools.json}, the result of {@code tools/list}: an
 * object with {@code tools}, the JSON-RPC answer that holds one under
 * {@code result}, or the array of tools). So this probe runs with the
 * declaration probes, after the integration tests; a missing file fails loud.
 * The check is public as {@link #omissions} for a black-box probe that reads
 * both from the running service.
 *
 * <p>C4.7 holds for every service, so this probe admits no declared departure.
 */
@ExtendWith(GuardProfileExtension.class)
public final class ToolSchemaProjectionProbe {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Test
    void every_closed_argument_of_every_tool_carries_every_declared_value(GuardProfile profile) {
        Map<String, Object> declaration = DeclarationShape.read(
            DeclarationShapeProbe.declarationOf(profile, ToolSchemaProjectionProbe.class));
        Path file = SourceTree.of(profile).tools();
        if (!Files.isRegularFile(file)) {
            throw new AssertionError(ToolSchemaProjectionProbe.class.getSimpleName() + " against " + profile.service()
                + ": no tool list at " + file.toAbsolutePath().normalize() + ". The probe reads the result of "
                + "tools/list the build writes from the running application; run it after the test that writes the "
                + "file, or set settings.SourceTree.tools to where the build writes it");
        }
        Findings findings = Findings.of(profile, ToolSchemaProjectionProbe.class, "C4.7");
        List<String> found = omissions(declaration, tools(file));
        for (String omission : found) {
            int colon = omission.indexOf(": ");
            findings.add(omission.substring(0, colon), omission.substring(colon + 2));
        }
        findings.assertNoneAdmittingNoDeparture("every tool schema that enumerates an argument's values enumerates "
                + "exactly the values the declaration declares for it",
            "Build the tool schema from the declaration (ADR-0039): enumerate every declared value of an argument, "
                + "or leave the argument open.");
    }

    /**
     * Every way the tool list departs from the declaration, one line per
     * argument as {@code <call> <argument path>: <what>}; empty where every
     * enumeration is the declared one.
     *
     * @param declaration the declaration as served, {@code calls} with their {@code arguments}
     * @param tools       the tools of {@code tools/list}, each with {@code name} and {@code inputSchema}
     */
    @SuppressWarnings("unchecked")
    public static List<String> omissions(Map<String, Object> declaration, List<Map<String, Object>> tools) {
        Map<String, Map<String, Object>> schemas = new LinkedHashMap<>();
        for (Map<String, Object> tool : tools) {
            schemas.put(String.valueOf(tool.get("name")), tool.get("inputSchema") instanceof Map<?, ?> schema
                ? (Map<String, Object>) schema : Map.of());
        }
        List<String> found = new ArrayList<>();
        List<?> calls = declaration.get("calls") instanceof List<?> list ? list : List.of();
        for (Object entry : calls) {
            Map<String, Object> call = entry instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
            String name = String.valueOf(call.get("identity"));
            List<?> arguments = call.get("arguments") instanceof List<?> list ? list : List.of();
            for (Object item : arguments) {
                Map<String, Object> argument = item instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
                if (!(argument.get("values") instanceof List<?> declared)) {
                    continue;
                }
                boolean underFields = "FIELDS".equals(argument.get("placement"));
                String path = (underFields ? "fields." : "") + argument.get("name");
                if (!schemas.containsKey(name)) {
                    found.add(name + " " + path + ": declares " + declared + " and the call has no tool");
                    continue;
                }
                Map<String, Object> property = property(schemas.get(name), String.valueOf(argument.get("name")),
                    underFields);
                if (property == null) {
                    found.add(name + " " + path + ": declares " + declared + " and is absent from the tool schema");
                    continue;
                }
                List<?> enumerated = enumerated(property);
                if (enumerated == null) {
                    continue;
                }
                List<Object> left = declared.stream().filter(value -> !enumerated.contains(value))
                    .map(Object.class::cast).toList();
                List<Object> added = enumerated.stream().filter(value -> !declared.contains(value))
                    .map(Object.class::cast).toList();
                if (!left.isEmpty()) {
                    found.add(name + " " + path + ": enumerates " + enumerated + " and leaves out the declared "
                        + left);
                }
                if (!added.isEmpty()) {
                    found.add(name + " " + path + ": enumerates " + enumerated + ", which names " + added
                        + " the declaration does not declare");
                }
            }
        }
        return found;
    }

    @SuppressWarnings("unchecked")
    private static List<?> enumerated(Map<String, Object> property) {
        if (property.get("enum") instanceof List<?> values) {
            return values;
        }
        if (property.get("items") instanceof Map<?, ?> items && items.get("enum") instanceof List<?> values) {
            return values;
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> property(Map<String, Object> schema, String argument, boolean underFields) {
        Map<String, Object> level = schema;
        if (underFields) {
            Object fields = properties(schema).get("fields");
            if (!(fields instanceof Map<?, ?>)) {
                return null;
            }
            level = (Map<String, Object>) fields;
        }
        Object found = properties(level).get(argument);
        return found instanceof Map<?, ?> ? (Map<String, Object>) found : null;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> properties(Map<String, Object> level) {
        return level.get("properties") instanceof Map<?, ?> properties ? (Map<String, Object>) properties : Map.of();
    }

    /** The tools of the tool list in {@code file}. */
    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> tools(Path file) {
        Object root;
        try {
            root = JSON.readValue(file.toFile(), Object.class);
        } catch (IOException e) {
            throw new UncheckedIOException("the tool list " + file + " is no JSON: " + e.getMessage(), e);
        }
        if (root instanceof Map<?, ?> object && object.get("result") instanceof Map<?, ?> result) {
            root = result;
        }
        if (root instanceof Map<?, ?> object && object.get("tools") instanceof List<?> list) {
            root = list;
        }
        if (!(root instanceof List<?> list)) {
            throw new IllegalStateException("the tool list " + file + " holds no list of tools under tools");
        }
        List<Map<String, Object>> tools = new ArrayList<>();
        for (Object tool : list) {
            if (tool instanceof Map<?, ?> map) {
                tools.add((Map<String, Object>) map);
            }
        }
        if (tools.isEmpty()) {
            throw new IllegalStateException("the tool list " + file + " holds no tool; a projection of nothing "
                + "passes whatever the declaration says");
        }
        return tools;
    }
}
