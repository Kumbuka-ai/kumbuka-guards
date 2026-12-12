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
import ai.kumbuka.guards.statics.GuardedClasses;
import ai.kumbuka.guards.statics.ProbeSettings;
import ai.kumbuka.guards.statics.ServiceClasses;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * A tool is named {@code <service>_<verb>}, and that name is the declaration's
 * identity of the call (C4.2, DEC-0043 R1).
 *
 * <p>Three names per call are compared: the identity and the REST name the
 * declaration publishes, and the tool name the assistant surface lists. The
 * rule holds when the REST name is a verb, the identity and the call are the
 * service name, an underscore and the REST name, and the tool list carries
 * exactly the identities, each once. The expectation of the prefix is the
 * service name of the profile, not the scheme the declaration states about
 * itself.
 *
 * <p>The declaration is the file the build writes (see
 * {@link DeclarationShapeProbe}); the tool list is the answer of a static
 * method of the service, by default {@code adapter.mcp.McpTools#names()}, which
 * every service carries to build {@code tools/list}.
 *
 * <h2>Settings</h2>
 *
 * <ul>
 *   <li>{@code toolNames}: the static method that lists the tools, as
 *       {@code class#method} relative to the base package; default
 *       {@code adapter.mcp.McpTools#names}.</li>
 *   <li>{@code catalogue}: where a decision fixes the calls of the service, the
 *       tool names of that catalogue, comma-separated; the identities and the
 *       tool list are then held to it, nothing more and nothing less.</li>
 * </ul>
 *
 * <p>Departures are declared per call, by its identity or tool name.
 */
@ExtendWith(GuardProfileExtension.class)
public final class ToolNameProbe {

    private static final Pattern VERB = Pattern.compile("[a-z]+(_[a-z]+)*");

    @Test
    @SuppressWarnings("unchecked")
    void every_tool_is_named_by_the_identity_of_its_call(GuardProfile profile) {
        ProbeSettings settings = ProbeSettings.of(profile, ToolNameProbe.class.getSimpleName(), "toolNames",
            "catalogue");
        Map<String, Object> declaration = DeclarationShape.read(
            DeclarationShapeProbe.declarationOf(profile, ToolNameProbe.class));
        Findings findings = Findings.of(profile, ToolNameProbe.class, "C4.2");
        String prefix = profile.service() + "_";

        List<String> identities = new ArrayList<>();
        if (declaration.get("calls") instanceof List<?> calls) {
            for (Object entry : calls) {
                Map<String, Object> call = entry instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
                String restName = String.valueOf(call.get("rest_name"));
                String identity = String.valueOf(call.get("identity"));
                identities.add(identity);
                if (!VERB.matcher(restName).matches()) {
                    findings.add(identity, "the REST name '" + restName + "' is no verb in lower case");
                } else if (!identity.equals(prefix + restName)) {
                    findings.add(identity, "the identity is not '" + prefix + restName + "', the service name and "
                        + "the REST name");
                }
                if (!identity.equals(String.valueOf(call.get("call")))) {
                    findings.add(identity, "the call is named '" + call.get("call") + "', not by its identity");
                }
            }
        }
        if (identities.isEmpty()) {
            throw new AssertionError(ToolNameProbe.class.getSimpleName() + " against " + profile.service()
                + ": the declaration declares no call, so no tool name can be compared");
        }

        List<String> tools = toolNames(profile, settings.string("toolNames", "adapter.mcp.McpTools#names"));
        differences(identities, tools, "an identity of the declaration", "listed as a tool")
            .forEach(findings::add);
        List<String> catalogue = settings.list("catalogue", List.of());
        if (!catalogue.isEmpty()) {
            differences(catalogue, identities, "a call of the catalogue", "declared").forEach(findings::add);
            differences(catalogue, tools, "a call of the catalogue", "listed as a tool").forEach(findings::add);
        }

        findings.assertNone("every tool is named <service>_<verb>, the identity the declaration publishes for its "
                + "call, and the tool list is the declaration",
            "Name each tool by the identity of its call and build the tool list from the declaration (ADR-0039); "
                + "a tool list that differs is a second vocabulary for one call.");
    }

    /** Every way {@code listed} differs from {@code expected}: an added, a doubled, a missing name. */
    static Map<String, String> differences(List<String> expected, List<String> listed, String what, String where) {
        Map<String, String> found = new LinkedHashMap<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String name : listed) {
            if (!expected.contains(name)) {
                found.put(name, "is " + where + " and is not " + what);
            } else if (!seen.add(name)) {
                found.put(name, "is " + where + " more than once");
            }
        }
        expected.stream().filter(name -> !listed.contains(name))
            .forEach(name -> found.put(name, "is " + what + " and is not " + where));
        return found;
    }

    private static List<String> toolNames(GuardProfile profile, String binding) {
        int hash = binding.indexOf('#');
        if (hash < 0) {
            throw new IllegalStateException("settings.ToolNameProbe.toolNames is '" + binding + "'; write it as "
                + "class#method relative to the base package");
        }
        String className = profile.basePackage() + "." + binding.substring(0, hash);
        Class<?> type = ServiceClasses.find(GuardedClasses.of(profile), className).orElseThrow(() -> new AssertionError(
            ToolNameProbe.class.getSimpleName() + " against " + profile.service() + ": no class " + className
                + " lists the tools. Carry the tool list there, or set settings.ToolNameProbe.toolNames to the "
                + "static method that lists them"));
        try {
            Method method = type.getDeclaredMethod(binding.substring(hash + 1));
            if (!Modifier.isStatic(method.getModifiers())) {
                throw new AssertionError(className + "#" + method.getName() + " is not static");
            }
            method.setAccessible(true);
            Object answer = method.invoke(null);
            if (!(answer instanceof Collection<?> names)) {
                throw new AssertionError(className + "#" + method.getName() + " answers no collection of names");
            }
            return names.stream().map(String::valueOf).toList();
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(ToolNameProbe.class.getSimpleName() + " against " + profile.service()
                + ": the tool list cannot be read from " + binding + ": " + e, e);
        }
    }
}
