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

import java.util.List;
import java.util.Map;

/**
 * The check order, measured on the wire (C1.3, C3.3, C8.3; DEC-0042).
 *
 * <p>A scope the caller cannot see answers {@code NOT_FOUND} whatever else is
 * wrong with the call: a create in it, a change without the conflict token, a
 * change and a removal with a stale one, on both surfaces. Answering the defect
 * instead would tell the caller the scope is there. A defect of the argument
 * form -- an undeclared argument, a page size that is no number, a cursor no
 * reader can read -- is decided before the scope and answers its 400 code, the
 * same whether the scope is visible or not. A route the service does not carry
 * answers in the envelope: {@code NOT_FOUND} without {@code data} for a path
 * below an object, {@code VERB_NOT_CARRIED} 405 with {@code Allow} and
 * {@code data.accepts} for a method or a colon verb the address does not carry.
 * A call without a token gets the protocol's challenge, no envelope.
 *
 * <p>The path below an object is the REST path of an object the probe creates
 * plus {@code addresses.unrouted_depth} segments of the kit's marker, one where
 * the probe fixture names no depth: a service whose addresses carry further
 * objects below an object names the depth from which it routes nothing. Where
 * it routes something at that depth after all, it does not answer
 * {@code NOT_FOUND} 404 and the probe is red. The method and the colon verb not
 * carried are tried on the object's own path.
 *
 * <p>The order of permission and lock (the permission refusal before
 * {@code SCOPE_LOCKED}) depends on roles held in the service's database and is
 * not measured here.
 *
 * <p>Admits no declared departure: C1.3 holds for every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class CheckOrderConformanceProbe {

    private static final String STALE = "stale-" + WireRules.MARK;

    @Test
    void an_invisible_scope_answers_not_found_and_a_form_defect_answers_first(GuardProfile profile,
                                                                               ServiceUnderTest service) {
        Findings findings = Findings.of(profile, CheckOrderConformanceProbe.class, "C1.3");
        Caller writer = service.writer();
        String invisibleScope = service.fixture().scopes().invisible();
        String visibleScope = service.fixture().scopes().visible();
        Bindings invisible = Bindings.in(invisibleScope).at(service.fixture().addresses().invisible());

        notFound(findings, "REST create in the invisible scope",
            service.rest(writer, Role.CREATE, invisible).send());
        notFound(findings, "MCP create in the invisible scope",
            writer.tool(service.tool(Role.CREATE), service.arguments(Role.CREATE, invisible)));
        notFound(findings, "REST update of the invisible object without a conflict token",
            service.rest(writer, Role.UPDATE, invisible).send());
        notFound(findings, "REST update of the invisible object with a stale conflict token",
            service.rest(writer, Role.UPDATE, invisible).header("If-Match", "\"" + STALE + "\"").send());
        notFound(findings, "MCP update of the invisible object without a conflict token",
            writer.tool(service.tool(Role.UPDATE), service.arguments(Role.UPDATE, invisible)));
        Map<String, Object> stale = service.arguments(Role.UPDATE, invisible);
        stale.put("conflict_token", STALE);
        notFound(findings, "MCP update of the invisible object with a stale conflict token",
            writer.tool(service.tool(Role.UPDATE), stale));
        if (service.fixture().call(Role.REMOVE).isPresent()) {
            notFound(findings, "REST remove of the invisible object with a stale conflict token",
                service.rest(writer, Role.REMOVE, invisible).header("If-Match", "\"" + STALE + "\"").send());
            Map<String, Object> remove = service.arguments(Role.REMOVE, invisible);
            remove.put("conflict_token", STALE);
            notFound(findings, "MCP remove of the invisible object with a stale conflict token",
                writer.tool(service.tool(Role.REMOVE), remove));
        }

        formFirst(findings, service, writer, invisibleScope, visibleScope);
        unrouted(findings, service, writer);

        Answer anonymous = service.rest(service.anonymous(), Role.LIST, Bindings.in(visibleScope)).send();
        if (anonymous.status() != 401 || anonymous.body().contains("\"reason\"")
                || anonymous.header("WWW-Authenticate") == null
                || !anonymous.header("WWW-Authenticate").startsWith("Bearer")) {
            findings.add("REST list without a token", "answered " + anonymous + " with WWW-Authenticate "
                + anonymous.header("WWW-Authenticate") + " where the protocol's challenge is due: 401, "
                + "WWW-Authenticate: Bearer, no envelope (DEC-0042)");
        }

        findings.assertNoneAdmittingNoDeparture("a scope the caller cannot see answers NOT_FOUND whatever else the "
                + "call gets wrong, a form defect answers its 400 code first, and a route not carried answers in "
                + "the envelope",
            "Decide grammar and argument form, then the scope's visibility, then the vocabulary, then the object, "
                + "in VerbSurface, and map the framework's 404 and 405 in the catch-all (C1.3, C3.3, C8.3).");
    }

    /** A form defect on the invisible scope answers its 400 code, the same answer as on the visible one. */
    private static void formFirst(Findings findings, ServiceUnderTest service, Caller writer, String invisibleScope,
                                  String visibleScope) {
        Bindings invisible = Bindings.in(invisibleScope);
        Bindings visible = Bindings.in(visibleScope);
        Answer unknownInvisible = service.rest(writer, Role.LIST, invisible).query(WireRules.MARK, "x").send();
        Answer unknownVisible = service.rest(writer, Role.LIST, visible).query(WireRules.MARK, "x").send();
        String wrong = WireRules.refusal(unknownInvisible, 400, "ARGUMENT_UNKNOWN");
        if (wrong != null) {
            findings.add("REST list of the invisible scope with an undeclared query parameter", wrong);
        } else if (!unknownInvisible.body().equals(unknownVisible.body())) {
            findings.add("REST list with an undeclared query parameter", "answered " + unknownInvisible
                + " on the invisible scope and " + unknownVisible + " on the visible one; the form is decided "
                + "without the scope, so the answer is the same");
        }
        Map<String, Object> mcpInvisible = service.arguments(Role.LIST, invisible);
        mcpInvisible.put(WireRules.MARK, "x");
        Map<String, Object> mcpVisible = service.arguments(Role.LIST, visible);
        mcpVisible.put(WireRules.MARK, "x");
        McpResult unknownOverMcp = writer.tool(service.tool(Role.LIST), mcpInvisible);
        McpResult unknownOverMcpVisible = writer.tool(service.tool(Role.LIST), mcpVisible);
        wrong = WireRules.refusal(unknownOverMcp, "ARGUMENT_UNKNOWN");
        if (wrong != null) {
            findings.add("MCP list of the invisible scope with an undeclared argument", wrong);
        } else if (!unknownOverMcp.structured().equals(unknownOverMcpVisible.structured())) {
            findings.add("MCP list with an undeclared argument", "answered " + unknownOverMcp.structured()
                + " on the invisible scope and " + unknownOverMcpVisible.structured() + " on the visible one");
        }
        wrong = WireRules.refusal(service.rest(writer, Role.LIST, invisible).query("page_size", "abc").send(),
            400, "PAGE_SIZE_REJECTED");
        if (wrong != null) {
            findings.add("REST list of the invisible scope with a page size that is no number", wrong);
        }
        Map<String, Object> size = service.arguments(Role.LIST, invisible);
        size.put("page_size", "abc");
        wrong = WireRules.refusal(writer.tool(service.tool(Role.LIST), size), "PAGE_SIZE_REJECTED");
        if (wrong != null) {
            findings.add("MCP list of the invisible scope with a page size that is no number", wrong);
        }
        wrong = WireRules.refusal(service.rest(writer, Role.LIST, invisible).query("after", "!" + WireRules.MARK + "!")
            .send(), 400, "CURSOR_MALFORMED");
        if (wrong != null) {
            findings.add("REST list of the invisible scope with a cursor nobody can read", wrong);
        }
    }

    /** A path below an object answers NOT_FOUND; a method and a colon verb not carried, VERB_NOT_CARRIED. */
    private static void unrouted(Findings findings, ServiceUnderTest service, Caller writer) {
        String address = (String) service.create().get("address");
        String path = Bindings.pathOf(address);
        Answer below = writer.get(Bindings.below(address, service.fixture().addresses().unroutedDepth()));
        if (below.status() != 404 || !WireRules.notFoundOffences(below.map()).isEmpty()) {
            findings.add("REST GET below an object", "answered " + below + " where the framework's 404 is due as "
                + "NOT_FOUND without data (C8.3, C8.4)");
        }
        verbNotCarried(findings, "REST PUT on an object", writer.request("PUT", path).json(Map.of()).send());
        verbNotCarried(findings, "REST POST of a colon verb nobody declares",
            writer.request("POST", path + ":" + WireRules.MARK).send());
    }

    private static void verbNotCarried(Findings findings, String what, Answer answer) {
        Object accepts = answer.at("data.accepts");
        String allow = answer.header("Allow");
        if (answer.status() != 405 || !"VERB_NOT_CARRIED".equals(answer.reason())
                || !(accepts instanceof List<?> list) || list.isEmpty() || allow == null || allow.isBlank()) {
            findings.add(what, "answered " + answer + " with Allow " + allow + " where VERB_NOT_CARRIED 405 is due, "
                + "with Allow and data.accepts naming the verbs carried at the address (C3.3)");
        }
    }

    private static void notFound(Findings findings, String what, Answer answer) {
        String wrong = WireRules.refusal(answer, 404, "NOT_FOUND");
        if (wrong != null) {
            findings.add(what, wrong);
        }
    }

    private static void notFound(Findings findings, String what, McpResult result) {
        String wrong = WireRules.refusal(result, "NOT_FOUND");
        if (wrong != null) {
            findings.add(what, wrong);
        }
    }
}
