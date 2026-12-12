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
import java.util.Set;

/**
 * Every answer about an object, and every page, has the shape the contract
 * fixes, on both surfaces (C6.1, C6.2, C6.4, C9.2).
 *
 * <p>An answer about one object carries {@code address}, {@code fields} (an
 * object), {@code conflict_token} and {@code next}, a list of
 * {@code {call, does}}, and {@code waiting_for} where {@code next} is empty;
 * every listing entry carries the same. The address is one on both surfaces,
 * complete, and taken by {@code read} unchanged. A page is exactly
 * {@code {objects, next_cursor}}, and the last page carries {@code objects}
 * alone. A refusal that falls once the route stands names the call it refused
 * under {@code data.attempted} in the names of the caller's surface;
 * {@code NOT_FOUND}, a refusal before the route, and a colon verb nobody
 * declares carry no {@code attempted}.
 *
 * <p>Admits no declared departure: C6 and C9.2 hold for every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class AnswerShapeConformanceProbe {

    private static final Set<String> STEP = Set.of("call", "does");

    @Test
    void answers_and_pages_have_the_contract_shape(GuardProfile profile, ServiceUnderTest service) {
        Findings findings = Findings.of(profile, AnswerShapeConformanceProbe.class, "C6.1, C9.2");
        Caller writer = service.writer();
        Bindings bindings = Bindings.in(service.fixture().scopes().visible());
        Map<String, Object> created = service.create(writer, bindings);
        String address = String.valueOf(created.get("address"));
        Bindings object = bindings.at(address);
        object(findings, "MCP create", created);
        McpResult read = writer.tool(service.tool(Role.READ), service.arguments(Role.READ, object));
        object(findings, "MCP read", read.structured());
        Answer rest = service.rest(writer, Role.READ, object).send();
        object(findings, "REST read", rest.map());
        Answer restCreated = service.rest(writer, Role.CREATE, Bindings.in(bindings.scope())).send();
        object(findings, "REST create", restCreated.map());
        if (!address.equals(read.at("address")) || !address.equals(rest.at("address"))) {
            findings.add("the address of one object", "is " + address + " on create, " + read.at("address")
                + " on an MCP read and " + rest.at("address") + " on a REST read; one address on both surfaces");
        }
        if (!address.startsWith(service.scheme() + "://")) {
            findings.add("the address " + address, "is not complete: it starts with no " + service.scheme()
                + ":// (C6.4)");
        }
        service.create(writer, Bindings.in(bindings.scope()));

        Map<String, Object> pageArguments = service.arguments(Role.LIST, bindings);
        pageArguments.put("page_size", 2);
        McpResult page = writer.tool(service.tool(Role.LIST), pageArguments);
        page(findings, "MCP list of two", page.structured(), true);
        Answer restPage = service.rest(writer, Role.LIST, bindings).query("page_size", 2).send();
        page(findings, "REST list of two", restPage.map(), true);
        if (page.at("objects") instanceof List<?> entries) {
            for (Object entry : entries) {
                String listed = String.valueOf(((Map<?, ?>) entry).get("address"));
                McpResult again = writer.tool(service.tool(Role.READ), service.arguments(Role.READ, object.at(listed)));
                if (again.isError()) {
                    findings.add("MCP read of the listed " + listed, "answered " + again + "; read takes every "
                        + "address an answer carries unchanged (C6.4)");
                }
            }
        }
        Answer last = service.rest(writer, Role.LIST, bindings).query("page_size", 200).send();
        for (int pages = 0; pages < 100 && last.at("next_cursor") instanceof String cursor; pages++) {
            last = service.rest(writer, Role.LIST, bindings).query("page_size", 200).query("after", cursor).send();
        }
        if (!last.map().keySet().equals(Set.of("objects"))) {
            findings.add("REST list, the last page", "carries " + last.map().keySet() + " where objects alone is due "
                + "(C9.2)");
        }

        attempted(service, writer, object, findings);

        findings.assertNoneAdmittingNoDeparture("every answer about an object carries address, fields, "
                + "conflict_token and next, every page is {objects, next_cursor}, and a refusal after the route "
                + "names its call",
            "Answer every object and listing entry with the members of C6.1, every page as C9.2 says, and put "
                + "attempted on every refusal once the route stands (C6.2, C8.7).");
    }

    private static void attempted(ServiceUnderTest service, Caller writer, Bindings object, Findings findings) {
        Map<String, Object> stale = service.arguments(Role.UPDATE, object.with(Bindings.fresh()));
        stale.put("conflict_token", "stale-" + WireRules.MARK);
        expectAttempted(findings, "MCP update with a stale token", writer.tool(service.tool(Role.UPDATE), stale).at(
            "data.attempted"), service.tool(Role.UPDATE));
        expectAttempted(findings, "MCP update without a token", writer.tool(service.tool(Role.UPDATE),
            service.arguments(Role.UPDATE, object.with(Bindings.fresh()))).at("data.attempted"), service.tool(Role.UPDATE));
        expectAttempted(findings, "REST update with a stale token", service.rest(writer, Role.UPDATE,
                object.with(Bindings.fresh())).header("If-Match", "\"stale-" + WireRules.MARK + "\"").send()
            .at("data.attempted"), service.restName(Role.UPDATE));
        expectAttempted(findings, "REST update without a token", service.rest(writer, Role.UPDATE,
            object.with(Bindings.fresh())).send().at("data.attempted"), service.restName(Role.UPDATE));
        expectAttempted(findings, "REST update without a token under Kumbuka-Surface: assistant",
            service.rest(writer, Role.UPDATE, object.with(Bindings.fresh())).header("Kumbuka-Surface", "assistant")
                .send().at("data.attempted"), service.tool(Role.UPDATE));
        expectAttempted(findings, "REST list of page size 0", service.rest(writer, Role.LIST,
            Bindings.in(object.scope())).query("page_size", 0).send().at("data.attempted"), service.restName(Role.LIST));

        McpResult absent = writer.tool(service.tool(Role.READ),
            service.arguments(Role.READ, object.at(service.fixture().addresses().absent())));
        if (absent.structured().containsKey("data")) {
            findings.add("MCP read of an absent address", "carries data " + absent.structured().get("data")
                + "; NOT_FOUND carries none (C8.4)");
        }
        Answer header = service.rest(writer, Role.READ, object).header("Kumbuka-Surface", "console").send();
        if (header.map().containsKey("data")) {
            findings.add("REST read under an invalid Kumbuka-Surface", "carries data " + header.at("data")
                + "; HEADER_INVALID falls before the route and carries none");
        }
        Answer noVerb = writer.request("POST", object.path() + ":" + WireRules.MARK).send();
        if (noVerb.at("data.attempted") != null) {
            findings.add("REST POST of a colon verb nobody declares", "names the call " + noVerb.at("data.attempted")
                + "; a colon that names no verb never became a call");
        }
    }

    private static void expectAttempted(Findings findings, String what, Object attempted, String expected) {
        if (!expected.equals(attempted)) {
            findings.add(what, "names the call " + attempted + " under data.attempted where " + expected
                + " is due (C6.2)");
        }
    }

    @SuppressWarnings("unchecked")
    private static void object(Findings findings, String what, Map<String, Object> answer) {
        for (String member : List.of("address", "fields", "conflict_token", "next")) {
            if (!answer.containsKey(member)) {
                findings.add(what, "carries no " + member + " in " + answer.keySet() + " (C6.1)");
            }
        }
        if (answer.containsKey("fields") && !(answer.get("fields") instanceof Map<?, ?>)) {
            findings.add(what, "carries fields that are no object (C6.1)");
        }
        if (answer.get("next") instanceof List<?> next) {
            for (Object step : next) {
                if (!(step instanceof Map<?, ?> map) || !STEP.equals(((Map<String, Object>) map).keySet())) {
                    findings.add(what, "carries the step " + step + " under next where {call, does} is due (C6.1)");
                }
            }
            if (next.isEmpty() && !answer.containsKey("waiting_for")) {
                findings.add(what, "carries an empty next and no waiting_for (C6.1)");
            }
        } else if (answer.containsKey("next")) {
            findings.add(what, "carries next that is no list (C6.1)");
        }
    }

    private static void page(Findings findings, String what, Map<String, Object> page, boolean entries) {
        if (!Set.of("objects", "next_cursor").containsAll(page.keySet()) || !page.containsKey("objects")) {
            findings.add(what, "carries " + page.keySet() + " where exactly objects and next_cursor are due (C9.2)");
        }
        if (entries && page.get("objects") instanceof List<?> objects) {
            for (Object entry : objects) {
                @SuppressWarnings("unchecked")
                Map<String, Object> map = entry instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
                object(findings, what + ", an entry", map);
            }
        }
    }
}
