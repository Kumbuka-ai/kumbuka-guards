/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes.isolation;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.probes.Answer;
import ai.kumbuka.guards.probes.Bindings;
import ai.kumbuka.guards.probes.Caller;
import ai.kumbuka.guards.probes.KitRealm;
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
import java.util.List;
import java.util.Map;

/**
 * A scope is visible to the callers the platform grants it, and to nobody
 * else of the same tenant, on both surfaces (ADR-0006 C7; C1.3; C8.4;
 * REQ-0017).
 *
 * <p>The writer lays down an object in the visible scope. The member of the
 * same tenant whom the fixture grants nothing -- a valid token, no scope --
 * reads it, changes it, removes it where the fixture names a removal, and lists
 * the scope, on REST and MCP: every call answers {@code NOT_FOUND}, the REST
 * body byte for byte the body of an absent address, so that nothing tells the
 * scope from one that does not exist. The writer's own listing of the scope,
 * page by page, holds the object and no address outside the scope.
 *
 * <p>The scope kinds of a service (private, global) and their particular codes
 * stay with the service. Admits no declared departure: the visibility of a
 * scope is the platform's answer, the same for every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class ScopeIsolationProbe {

    @Test
    void a_member_without_a_grant_finds_nothing_of_a_scope(GuardProfile profile, ServiceUnderTest service) {
        Findings findings = Findings.of(profile, ScopeIsolationProbe.class, "ADR-0006 C7");
        Caller writer = service.writer();
        Caller stranger = service.as(KitRealm.Identity.ROLELESS);
        String scope = service.fixture().scopes().visible();
        Bindings visible = Bindings.in(scope);
        String address = String.valueOf(service.create(writer, visible).get("address"));
        Bindings object = visible.at(address);
        String absent = service.rest(stranger, Role.READ, visible.at(service.fixture().addresses().absent()))
            .send().body();

        notFound(findings, "REST read of the object by a member without a grant",
            service.rest(stranger, Role.READ, object).send(), absent);
        notFound(findings, "REST update of the object by a member without a grant",
            service.rest(stranger, Role.UPDATE, object.with(Bindings.fresh())).send(), absent);
        notFound(findings, "REST list of the scope by a member without a grant",
            service.rest(stranger, Role.LIST, visible).send(), absent);
        notFound(findings, "MCP read of the object by a member without a grant",
            stranger.tool(service.tool(Role.READ), service.arguments(Role.READ, object)));
        notFound(findings, "MCP update of the object by a member without a grant",
            stranger.tool(service.tool(Role.UPDATE), service.arguments(Role.UPDATE, object.with(Bindings.fresh()))));
        notFound(findings, "MCP list of the scope by a member without a grant",
            stranger.tool(service.tool(Role.LIST), service.arguments(Role.LIST, visible)));
        if (service.fixture().call(Role.REMOVE).isPresent()) {
            notFound(findings, "REST remove of the object by a member without a grant",
                service.rest(stranger, Role.REMOVE, object).send(), absent);
            notFound(findings, "MCP remove of the object by a member without a grant",
                stranger.tool(service.tool(Role.REMOVE), service.arguments(Role.REMOVE, object)));
        }

        List<String> listed = listed(service, writer, visible);
        if (!listed.contains(address)) {
            findings.add("REST list of the scope by the writer", "it does not hold " + address + ", which the writer "
                + "laid down there");
        }
        listed.stream().filter(seen -> !scope.equals(Bindings.scopeOf(seen))).forEach(seen -> findings.add(
            "REST list of the scope by the writer", "it holds " + seen + ", an address outside the scope " + scope));

        findings.assertNoneAdmittingNoDeparture("a member of the tenant without a grant finds nothing of a scope, "
                + "and a scope lists its own objects alone",
            "Take the scopes a caller may address from the platform's answer alone, and answer NOT_FOUND for any "
                + "other, before anything else that depends on the scope (ADR-0006 C7, C1.3).");
    }

    /** The addresses the writer's listing of the scope holds, every page of it. */
    private static List<String> listed(ServiceUnderTest service, Caller writer, Bindings visible) {
        List<String> addresses = new ArrayList<>();
        String cursor = null;
        for (int page = 0; page < 50; page++) {
            Caller.Request request = service.rest(writer, Role.LIST, visible).query("page_size", 200);
            if (cursor != null) {
                request.query("after", cursor);
            }
            Answer answer = request.send();
            if (answer.status() != 200 || !(answer.at("objects") instanceof List<?> objects)) {
                return addresses;
            }
            for (Object entry : objects) {
                if (entry instanceof Map<?, ?> map && map.get("address") instanceof String seen) {
                    addresses.add(seen);
                }
            }
            if (!(answer.at("next_cursor") instanceof String next)) {
                return addresses;
            }
            cursor = next;
        }
        return addresses;
    }

    private static void notFound(Findings findings, String what, Answer answer, String absent) {
        String wrong = WireRules.refusal(answer, 404, "NOT_FOUND");
        if (wrong != null) {
            findings.add(what, wrong);
        } else if (!answer.body().equals(absent)) {
            findings.add(what, "answered " + answer.body() + ", and an absent address " + absent + "; one body "
                + "byte for byte, so that nothing tells the scope apart (C8.4)");
        }
    }

    private static void notFound(Findings findings, String what, McpResult result) {
        String wrong = WireRules.refusal(result, "NOT_FOUND");
        if (wrong != null) {
            findings.add(what, wrong);
        }
    }
}
