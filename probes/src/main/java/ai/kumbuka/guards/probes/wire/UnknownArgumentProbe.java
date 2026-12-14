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
import ai.kumbuka.guards.probes.McpResult;
import ai.kumbuka.guards.probes.ProbeFixture;
import ai.kumbuka.guards.probes.ProbeFixture.Role;
import ai.kumbuka.guards.probes.ServiceExtension;
import ai.kumbuka.guards.probes.ServiceUnderTest;
import ai.kumbuka.guards.probes.WireRules;
import ai.kumbuka.guards.statics.Findings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every surface refuses an argument it does not declare, at every depth, with
 * {@code ARGUMENT_UNKNOWN}; nothing is dropped silently (C7.8).
 *
 * <p>Every call of the probe fixture, each with arguments that pass its form
 * check: on MCP an undeclared member at the top level and one inside
 * {@code fields} (where a call declares no {@code fields}, the member is itself
 * undeclared); on REST one in the query, and for a call that takes a body one
 * at its top level and one inside its {@code fields}. Each is refused as
 * {@code ARGUMENT_UNKNOWN} with {@code data.accepts}, and no refusal repeats the
 * undeclared name.
 *
 * <p>The listing has no case inside {@code fields}: there {@code fields} is a
 * filter, open by field name, and no record of declared members, and a filter
 * on a field the service does not know is refused by the service's own refusal
 * of a filter (C8.7), not by C7.8. The listing's cases at the top level and in
 * the query run as for every call.
 *
 * <p>Admits no declared departure: C7.8 holds for every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class UnknownArgumentProbe {

    @Test
    void every_call_refuses_an_undeclared_argument_on_both_surfaces(GuardProfile profile, ServiceUnderTest service) {
        Findings findings = Findings.of(profile, UnknownArgumentProbe.class, "C7.8");
        Caller writer = service.writer();
        String scope = service.fixture().scopes().visible();
        for (Role role : Role.values()) {
            if (service.fixture().call(role).isEmpty()) {
                continue;
            }
            Bindings bindings = Bindings.in(scope);
            if (role != Role.CREATE && role != Role.LIST) {
                bindings = bindings.at(String.valueOf(service.create(writer, Bindings.in(scope)).get("address")));
            }
            String tool = service.tool(role);
            Map<String, Object> top = service.arguments(role, bindings);
            top.put(WireRules.MARK, "x");
            refused(findings, "MCP " + tool + " with an undeclared argument at the top level", writer.tool(tool, top));
            if (role != Role.LIST) {
                Map<String, Object> inside = service.arguments(role, bindings);
                inside.put("fields", with(inside.get("fields")));
                refused(findings, "MCP " + tool + " with an undeclared member inside fields",
                    writer.tool(tool, inside));
            }

            String name = service.restName(role);
            refused(findings, "REST " + name + " with an undeclared query parameter",
                service.rest(writer, role, bindings).query(WireRules.MARK, "x").send());
            ProbeFixture.Rest rest = service.fixture().required(role).rest();
            if (rest.body().isPresent()) {
                Map<String, Object> body = service.restBody(role, bindings);
                body.put(WireRules.MARK, "x");
                refused(findings, "REST " + name + " with an undeclared member at the top level of the body",
                    service.rest(writer, role, bindings).json(body).send());
                Map<String, Object> deeper = service.restBody(role, bindings);
                if (role != Role.LIST && deeper.containsKey("fields")) {
                    deeper.put("fields", with(deeper.get("fields")));
                    refused(findings, "REST " + name + " with an undeclared member inside the body's fields",
                        service.rest(writer, role, bindings).json(deeper).send());
                }
            }
        }
        findings.assertNoneAdmittingNoDeparture("an undeclared argument is refused as ARGUMENT_UNKNOWN on every call, "
                + "both surfaces, at the top level and inside fields",
            "Close every surface against the declared arguments at every depth, and refuse the rest with "
                + "ARGUMENT_UNKNOWN and data.accepts (C7.8).");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> with(Object fields) {
        Map<String, Object> extended = fields instanceof Map<?, ?> map
            ? new LinkedHashMap<>((Map<String, Object>) map) : new LinkedHashMap<>();
        extended.put(WireRules.MARK, "x");
        return extended;
    }

    private static void refused(Findings findings, String what, McpResult result) {
        check(findings, what, result.isError(), result.structured().get("reason"), result.at("data.accepts"),
            result.answer().body(), result.toString());
    }

    private static void refused(Findings findings, String what, Answer answer) {
        check(findings, what, answer.status() == 400, answer.reason(), answer.at("data.accepts"), answer.body(),
            answer.toString());
    }

    private static void check(Findings findings, String what, boolean refused, Object reason, Object accepts,
                              String body, String shown) {
        if (!refused || !"ARGUMENT_UNKNOWN".equals(reason)) {
            findings.add(what, "answered " + shown + " where ARGUMENT_UNKNOWN is due; nothing is dropped silently");
        } else if (!(accepts instanceof List<?>)) {
            findings.add(what, "carries no data.accepts naming what the call accepts");
        } else if (body.contains(WireRules.MARK)) {
            findings.add(what, "repeats the undeclared name (DEC-0043 R19)");
        }
    }
}
