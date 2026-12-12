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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.Map;

/**
 * The REST surface with {@code Kumbuka-Surface: assistant} answers as the
 * service's own MCP adapter answers, and that is all the header changes
 * (C14.4, C14.5, C6.2).
 *
 * <p>With the header, the REST body of a read, a page, a refusal of an absent
 * object and a refusal for a stale token is the structured content the MCP
 * adapter answers to the same call, compared as JSON; the calls named under
 * {@code next} and {@code attempted} are tool names. Without it, they are the
 * REST names of the declaration. Any other value, the empty one included, and
 * the header sent twice, are {@code HEADER_INVALID} 400 with no {@code data},
 * decided after authentication and before anything else: before the route, the
 * method, the object, the scope, the body and the arguments. Its message names
 * the header and its one value. The MCP adapter does not read the header.
 *
 * <p>Admits no declared departure: C14.4 and C14.5 hold for every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class SurfaceHeaderProbe {

    private static final String HEADER = "Kumbuka-Surface";
    private static final String ASSISTANT = "assistant";

    @Test
    void the_header_changes_the_names_and_nothing_else(GuardProfile profile, ServiceUnderTest service) {
        Findings findings = Findings.of(profile, SurfaceHeaderProbe.class, "C14.4, C14.5");
        Caller writer = service.writer();
        Bindings bindings = Bindings.in(service.fixture().scopes().visible());
        Map<String, Object> created = service.create(writer, bindings);
        Bindings object = bindings.at(String.valueOf(created.get("address")));
        Map<String, String> restNames = service.restNames();

        Answer read = service.rest(writer, Role.READ, object).header(HEADER, ASSISTANT).send();
        same(findings, "REST read under the header", read,
            writer.tool(service.tool(Role.READ), service.arguments(Role.READ, object)));
        names(findings, "REST read under the header", read.at("next"), restNames.keySet().stream().toList());
        names(findings, "REST read without the header", service.rest(writer, Role.READ, object).send().at("next"),
            List.copyOf(restNames.values()));

        Map<String, Object> page = service.arguments(Role.LIST, bindings);
        page.put("page_size", 2);
        same(findings, "REST list under the header",
            service.rest(writer, Role.LIST, bindings).query("page_size", 2).header(HEADER, ASSISTANT).send(),
            writer.tool(service.tool(Role.LIST), page));

        Bindings absent = bindings.at(service.fixture().addresses().absent());
        same(findings, "REST read of an absent address under the header",
            service.rest(writer, Role.READ, absent).header(HEADER, ASSISTANT).send(),
            writer.tool(service.tool(Role.READ), service.arguments(Role.READ, absent)));

        String stale = "stale-" + WireRules.MARK;
        Bindings change = object.with(Bindings.fresh());
        Answer refused = service.rest(writer, Role.UPDATE, change).header(HEADER, ASSISTANT)
            .header("If-Match", "\"" + stale + "\"").send();
        Map<String, Object> staleOverMcp = service.arguments(Role.UPDATE, change);
        staleOverMcp.put("conflict_token", stale);
        same(findings, "REST update with a stale token under the header", refused,
            writer.tool(service.tool(Role.UPDATE), staleOverMcp));
        Object attempted = refused.at("data.attempted");
        if (!service.tool(Role.UPDATE).equals(attempted)) {
            findings.add("REST update with a stale token under the header", "names the call " + attempted
                + " where the tool name " + service.tool(Role.UPDATE) + " is due (C6.2)");
        }
        Object restAttempted = service.rest(writer, Role.UPDATE, change).header("If-Match", "\"" + stale + "\"")
            .send().at("data.attempted");
        if (!service.restName(Role.UPDATE).equals(restAttempted)) {
            findings.add("REST update with a stale token", "names the call " + restAttempted + " where the REST name "
                + service.restName(Role.UPDATE) + " is due (C6.2)");
        }

        for (String value : List.of("mcp", "Assistant", "rest", "")) {
            invalid(findings, "REST create under Kumbuka-Surface: '" + value + "'",
                service.rest(writer, Role.CREATE, Bindings.in(bindings.scope())).header(HEADER, value).send());
        }
        invalid(findings, "REST create with the header twice",
            service.rest(writer, Role.CREATE, Bindings.in(bindings.scope())).header(HEADER, ASSISTANT)
                .header(HEADER, ASSISTANT).send());

        String path = object.path();
        invalid(findings, "a colon verb nobody declares, under a wrong header",
            writer.request("POST", path + ":" + WireRules.MARK).header(HEADER, "mcp").send());
        invalid(findings, "a method the address does not carry, under a wrong header",
            writer.request("PUT", path).json(Map.of()).header(HEADER, "mcp").send());
        invalid(findings, "an absent object, under a wrong header",
            service.rest(writer, Role.READ, absent).header(HEADER, "mcp").send());
        invalid(findings, "the invisible scope, under a wrong header",
            service.rest(writer, Role.LIST, Bindings.in(service.fixture().scopes().invisible()))
                .header(HEADER, "mcp").send());
        invalid(findings, "a body that is no JSON, under a wrong header",
            service.rest(writer, Role.CREATE, Bindings.in(bindings.scope())).body("[not json").header(HEADER, "mcp")
                .send());
        invalid(findings, "an undeclared query parameter, under a wrong header",
            service.rest(writer, Role.LIST, bindings).query(WireRules.MARK, "x").header(HEADER, "mcp").send());

        Map<String, Object> envelope = Json.object("jsonrpc", "2.0", "id", 1, "method", "tools/call", "params",
            Json.object("name", service.tool(Role.READ), "arguments", service.arguments(Role.READ, object)));
        McpResult plain = writer.tool(service.tool(Role.READ), service.arguments(Role.READ, object));
        Answer withHeader = writer.request("POST", "/mcp").header(HEADER, "mcp").json(envelope).send();
        if (withHeader.status() != 200 || !plain.structured().equals(new McpResult(withHeader).structured())) {
            findings.add("MCP read under Kumbuka-Surface: mcp", "answered " + withHeader + " where the answer "
                + "without the header is due: the MCP adapter does not read it (C14.4)");
        }

        findings.assertNoneAdmittingNoDeparture("the header answers in the assistant's names, an invalid one is "
                + "HEADER_INVALID before anything else, and the MCP adapter ignores it",
            "Read Kumbuka-Surface on every REST call after authentication: absent, REST names; assistant, the MCP "
                + "adapter's answer; anything else, HEADER_INVALID 400 without data (C14.4, C14.5).");
    }

    private static void same(Findings findings, String what, Answer overRest, McpResult overMcp) {
        if (!overRest.map().equals(overMcp.structured())) {
            findings.add(what, "answered " + overRest.body() + " where the MCP adapter's answer to the same call is "
                + "due: " + overMcp.structured());
        }
    }

    /** Every call under {@code next} is one of {@code allowed}. */
    private static void names(Findings findings, String what, Object next, List<String> allowed) {
        if (!(next instanceof List<?> steps)) {
            return;
        }
        for (Object step : steps) {
            Object call = Json.at(step, "call");
            if (!allowed.contains(String.valueOf(call))) {
                findings.add(what, "names the call " + call + " under next, where one of " + allowed + " is due (C6.2)");
            }
        }
    }

    private static void invalid(Findings findings, String what, Answer answer) {
        String message = answer.text("message");
        if (answer.status() != 400 || !"HEADER_INVALID".equals(answer.reason()) || answer.map().containsKey("data")
                || message == null || !message.contains(HEADER) || !message.contains(ASSISTANT)) {
            findings.add(what, "answered " + answer + " where HEADER_INVALID 400 without data, its message naming "
                + HEADER + " and " + ASSISTANT + ", is due before anything else is read (C14.5)");
        }
    }
}
