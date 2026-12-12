/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes.wire;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.probes.Answer;
import ai.kumbuka.guards.probes.Bindings;
import ai.kumbuka.guards.probes.Caller;
import ai.kumbuka.guards.probes.Json;
import ai.kumbuka.guards.probes.McpResult;
import ai.kumbuka.guards.probes.ProbeFixture.Role;
import ai.kumbuka.guards.probes.ServiceExtension;
import ai.kumbuka.guards.probes.ServiceUnderTest;
import ai.kumbuka.guards.probes.WireRules;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.ProbeSettings;
import ai.kumbuka.guards.statics.declaration.ToolSchemaProjectionProbe;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The MCP adapter speaks the protocol the contract fixes (C4.1 to C4.5, C4.7).
 *
 * <p>JSON-RPC 2.0 at {@code POST /mcp}, protocol {@code 2025-06-18}; the methods
 * {@code initialize}, {@code ping}, {@code tools/list} and {@code tools/call}; a
 * notification acknowledged with 202 and nothing. {@code tools/list} is the
 * declaration: its names are the identities {@code GET /api/declaration}
 * publishes, in its order, and every declared value of an argument is accepted
 * by the tool schema ({@code ToolSchemaProjectionProbe.omissions}). An unknown
 * tool, a call without a name and a name that is no text are the protocol's
 * -32602 with the declared tool names under {@code error.data.accepts} and no
 * part of what arrived; an unknown method is -32601. A refused call is a tool
 * result with {@code isError} carrying the envelope, as structured content and
 * as text. {@code serverInfo.version} is the version the image was built as,
 * which the profile names.
 *
 * <p>Settings: {@code version} (required), the version the image under test
 * was built as. Admits no declared departure: C4.1 to C4.5 hold for every
 * service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class McpProtocolProbe {

    @Test
    void the_adapter_speaks_the_protocol_the_contract_fixes(GuardProfile profile, ServiceUnderTest service) {
        String version = ProbeSettings.of(profile, McpProtocolProbe.class.getSimpleName(), "version")
            .required("version", "serverInfo.version is held against the version the image was built as (C4.5)");
        Findings findings = Findings.of(profile, McpProtocolProbe.class, "C4.1");
        Caller writer = service.writer();

        Answer initialize = writer.rpc("initialize", Map.of());
        expect(findings, "initialize jsonrpc", initialize.at("jsonrpc"), "2.0");
        expect(findings, "initialize protocolVersion", initialize.at("result.protocolVersion"), "2025-06-18");
        expect(findings, "initialize serverInfo.version", initialize.at("result.serverInfo.version"), version);
        if (!(initialize.at("result.capabilities") instanceof Map<?, ?> capabilities)
                || !capabilities.containsKey("tools")) {
            findings.add("initialize capabilities", "names no tools in " + initialize);
        }

        Answer ping = writer.rpc("ping", Map.of());
        if (!(ping.at("result") instanceof Map<?, ?> empty) || !empty.isEmpty() || ping.map().containsKey("error")) {
            findings.add("ping", "answered " + ping + " where an empty result is due");
        }

        Answer listed = writer.rpc("tools/list", Map.of());
        List<String> names = names(listed);
        if (!names.equals(identities(service))) {
            findings.add("tools/list", "names the tools " + names + " where the identities of the declaration are "
                + "due, in its order: " + identities(service) + " (C4.2)");
        }
        for (String omission : ToolSchemaProjectionProbe.omissions(service.declaration(), toolList(listed))) {
            int colon = omission.indexOf(": ");
            findings.add("tools/list " + omission.substring(0, colon), omission.substring(colon + 2) + " (C4.7)");
        }

        String unknown = profile.service() + "_" + WireRules.MARK;
        unknownTool(findings, "tools/call of an unknown tool", writer.rpc("tools/call",
            Json.object("name", unknown, "arguments", Map.of())), names, WireRules.MARK);
        Answer nameless = writer.rpc("tools/call", Json.object("arguments", Map.of()));
        unknownTool(findings, "tools/call without a name", nameless, names, null);
        if (String.valueOf(nameless.at("error.message")).contains("null")) {
            findings.add("tools/call without a name", "says null for the absent name: " + nameless);
        }
        unknownTool(findings, "tools/call of a name that is no text", writer.rpc("tools/call",
            Json.object("name", 4711, "arguments", Map.of())), names, "4711");

        Answer method = writer.rpc("tools/" + WireRules.MARK, Map.of());
        if (!Integer.valueOf(-32601).equals(method.at("error.code")) || method.body().contains(WireRules.MARK)) {
            findings.add("an unknown method", "answered " + method + " where -32601 without the method's name is "
                + "due (C4.3)");
        }

        Answer notification = writer.request("POST", "/mcp")
            .json(Json.object("jsonrpc", "2.0", "method", "notifications/initialized")).send();
        if (notification.status() != 202 || !notification.body().isEmpty()) {
            findings.add("a notification", "answered " + notification + " where 202 and nothing is due (C4.1)");
        }

        Bindings absent = Bindings.in(service.fixture().scopes().visible()).at(service.fixture().addresses().absent());
        McpResult refused = writer.tool(service.tool(Role.READ), service.arguments(Role.READ, absent));
        if (!refused.isError() || !Set.of("reason", "message").equals(refused.structured().keySet())
                || !"NOT_FOUND".equals(refused.at("reason")) || !refused.text().contains("\"reason\":\"NOT_FOUND\"")) {
            findings.add("tools/call refused", "answered " + refused + " where a tool result with isError carrying "
                + "the envelope {reason, message}, as structured content and as text, is due (C4.4)");
        }

        findings.assertNoneAdmittingNoDeparture("the MCP adapter speaks JSON-RPC 2.0 and MCP 2025-06-18 as the "
                + "contract fixes",
            "Hand-write the adapter as C4.1 to C4.5 say: tools/list from the declaration, -32602 with "
                + "error.data.accepts, -32601, 202 for a notification, refusals as isError tool results.");
    }

    private static void expect(Findings findings, String what, Object actual, Object expected) {
        if (!expected.equals(actual)) {
            findings.add(what, "is " + actual + " where " + expected + " is due");
        }
    }

    private static void unknownTool(Findings findings, String what, Answer answer, List<String> names, String sent) {
        if (!Integer.valueOf(-32602).equals(answer.at("error.code"))
                || !names.equals(Json.texts(answer.json(), "error.data.accepts")) || answer.map().containsKey("result")) {
            findings.add(what, "answered " + answer + " where -32602 with the declared tool names under "
                + "error.data.accepts is due (C4.3)");
        }
        if (sent != null && answer.body().contains(sent)) {
            findings.add(what, "repeats what arrived, " + sent + " (C4.3)");
        }
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> toolList(Answer listed) {
        return listed.at("result.tools") instanceof List<?> tools ? (List<Map<String, Object>>) tools : List.of();
    }

    private static List<String> names(Answer listed) {
        return toolList(listed).stream().map(tool -> String.valueOf(tool.get("name"))).toList();
    }

    @SuppressWarnings("unchecked")
    private static List<String> identities(ServiceUnderTest service) {
        return service.declaration().get("calls") instanceof List<?> calls
            ? calls.stream().map(call -> String.valueOf(((Map<String, Object>) call).get("identity"))).toList()
            : List.of();
    }
}
