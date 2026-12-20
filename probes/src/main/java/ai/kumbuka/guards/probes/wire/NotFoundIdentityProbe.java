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
import ai.kumbuka.guards.probes.ProbeFixture.Role;
import ai.kumbuka.guards.probes.ServiceExtension;
import ai.kumbuka.guards.probes.ServiceUnderTest;
import ai.kumbuka.guards.probes.WireRules;
import ai.kumbuka.guards.statics.Findings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@code NOT_FOUND} is one answer, byte for byte, whatever its cause (C8.4,
 * DEC-0042): an object that is not there, an object in a scope the caller
 * cannot see, an address no scope answers to, and a path no route carries.
 *
 * <p>The three addresses come from the probe fixture and from the absent one
 * with its scope replaced by one that exists nowhere. On REST, on REST under
 * {@code Kumbuka-Surface: assistant}, and on MCP, for a read and for a write,
 * the answers are compared byte for byte, the envelope carries no {@code data},
 * and the MCP text equals the REST body: a difference of one byte would tell a
 * caller which of the causes it hit.
 *
 * <p>The path no route carries is the REST path of the absent address plus
 * {@code addresses.unrouted_depth} segments of the kit's marker, one where the
 * probe fixture names no depth: a service whose addresses carry further objects
 * below an object names the depth from which it routes nothing. Where it routes
 * something at that depth after all, it does not answer {@code NOT_FOUND} 404
 * and the probe is red.
 *
 * <p>Admits no declared departure: C8.4 holds for every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class NotFoundIdentityProbe {

    @Test
    void absent_invisible_and_unroutable_answer_the_same_bytes(GuardProfile profile, ServiceUnderTest service) {
        Findings findings = Findings.of(profile, NotFoundIdentityProbe.class, "C8.4");
        Caller writer = service.writer();
        String absent = service.fixture().addresses().absent();
        Map<String, String> causes = new LinkedHashMap<>();
        causes.put("absent", absent);
        causes.put("invisible", service.fixture().addresses().invisible());
        causes.put("unroutable", Bindings.withScope(absent, "nowhere-" + Bindings.fresh()));

        Map<String, Answer> overRest = new LinkedHashMap<>();
        Map<String, Answer> asAssistant = new LinkedHashMap<>();
        Map<String, McpResult> overMcp = new LinkedHashMap<>();
        Map<String, McpResult> writes = new LinkedHashMap<>();
        causes.forEach((cause, address) -> {
            Bindings at = Bindings.in(Bindings.scopeOf(address)).at(address);
            overRest.put(cause, service.rest(writer, Role.READ, at).send());
            asAssistant.put(cause, service.rest(writer, Role.READ, at).header("Kumbuka-Surface", "assistant").send());
            overMcp.put(cause, writer.tool(service.tool(Role.READ), service.arguments(Role.READ, at)));
            Map<String, Object> write = service.arguments(Role.UPDATE, at);
            write.put("conflict_token", "stale-" + WireRules.MARK);
            writes.put(cause, writer.tool(service.tool(Role.UPDATE), write));
        });
        overRest.put("unrouted", writer.get(Bindings.below(absent, service.fixture().addresses().unroutedDepth())));

        oneAnswer(findings, "REST read", overRest);
        oneAnswer(findings, "REST read under Kumbuka-Surface: assistant", asAssistant);
        oneTool(findings, "MCP read", overMcp);
        oneTool(findings, "MCP update", writes);
        McpResult firstOverMcp = overMcp.get("absent");
        if (!firstOverMcp.text().equals(overRest.get("absent").body())) {
            findings.add("MCP read of the absent address", "carries the text " + firstOverMcp.text()
                + " where the REST body " + overRest.get("absent").body() + " is due: one answer on every surface");
        }

        findings.assertNoneAdmittingNoDeparture("NOT_FOUND is one answer, without data, for an absent, an invisible "
                + "and an unroutable address and an unrouted path",
            "Answer every cause with the same envelope {reason, message}, byte for byte, on both surfaces (C8.4).");
    }

    private static void oneAnswer(Findings findings, String surface, Map<String, Answer> answers) {
        List<String> bodies = new ArrayList<>();
        answers.forEach((cause, answer) -> {
            List<String> offences = WireRules.notFoundOffences(answer.map());
            if (answer.status() != 404 || !offences.isEmpty()) {
                findings.add(surface + " of the " + cause + " address", "answered " + answer + offences
                    + " where NOT_FOUND 404 without data is due");
            }
            if (!bodies.contains(answer.body())) {
                bodies.add(answer.body());
            }
        });
        if (bodies.size() > 1) {
            findings.add(surface, "answers " + bodies.size() + " different bodies " + bodies + " where one answer is "
                + "due for every cause");
        }
    }

    private static void oneTool(Findings findings, String surface, Map<String, McpResult> results) {
        List<String> texts = new ArrayList<>();
        results.forEach((cause, result) -> {
            List<String> offences = WireRules.notFoundOffences(result.structured());
            if (!result.isError() || !offences.isEmpty()) {
                findings.add(surface + " of the " + cause + " address", "answered " + result + offences
                    + " where a tool error NOT_FOUND without data is due");
            }
            if (!texts.contains(result.text())) {
                texts.add(result.text());
            }
        });
        if (texts.size() > 1) {
            findings.add(surface, "answers " + texts.size() + " different texts " + texts + " where one answer is "
                + "due for every cause");
        }
    }
}
