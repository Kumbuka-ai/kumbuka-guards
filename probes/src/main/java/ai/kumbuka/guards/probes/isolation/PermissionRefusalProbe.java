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

import java.util.Map;
import java.util.Set;

/**
 * The code of a permission refusal on the wire (C8.7, the rows
 * {@code SCOPE_READ_ONLY} and {@code ROLE_INSUFFICIENT} and the 403 class;
 * REQ-0017; C15.3).
 *
 * <p>The reader of the kit realm holds read permissions alone in the visible
 * scope. A create there, and a change and a removal of the writer's object,
 * answer {@code SCOPE_READ_ONLY} 403 on REST and a tool error of that code on
 * MCP, with a message and nothing under {@code data} but {@code attempted}: the
 * row's column {@code data} names no member. The identity of the tenant that
 * holds no permission of the service in any scope sees no scope of it: its
 * create answers {@code NOT_FOUND} 404, never a permission refusal. Nothing the
 * refused calls sent is laid down.
 *
 * <p>Which permissions a caller holds is the service's data, laid down by the
 * probe fixture (and, for a service that still reads them from the token, the
 * roles of {@code settings.Identity.readerRoles}). Admits no declared
 * departure: C8.7 holds for every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class PermissionRefusalProbe {

    @Test
    void a_reader_is_refused_with_scope_read_only_and_a_caller_without_permissions_finds_nothing(
            GuardProfile profile, ServiceUnderTest service) {
        Findings findings = Findings.of(profile, PermissionRefusalProbe.class, "C8.7");
        Caller reader = service.reader();
        Caller writer = service.writer();
        Bindings visible = Bindings.in(service.fixture().scopes().visible());
        Map<String, Object> created = service.create(writer, visible);
        Bindings object = visible.at(String.valueOf(created.get("address")));
        String token = String.valueOf(created.get("conflict_token"));

        Bindings create = visible.with(Bindings.fresh());
        readOnly(findings, "REST create by the reader", service.rest(reader, Role.CREATE, create).send());
        readOnly(findings, "MCP create by the reader",
            reader.tool(service.tool(Role.CREATE), service.arguments(Role.CREATE, create)));
        Bindings change = object.with(Bindings.fresh());
        readOnly(findings, "REST update of the writer's object by the reader",
            service.rest(reader, Role.UPDATE, change).header("If-Match", "\"" + token + "\"").send());
        Map<String, Object> update = service.arguments(Role.UPDATE, change);
        update.put("conflict_token", token);
        readOnly(findings, "MCP update of the writer's object by the reader",
            reader.tool(service.tool(Role.UPDATE), update));
        if (service.fixture().call(Role.REMOVE).isPresent()) {
            readOnly(findings, "REST remove of the writer's object by the reader",
                service.rest(reader, Role.REMOVE, object).header("If-Match", "\"" + token + "\"").send());
            Map<String, Object> remove = service.arguments(Role.REMOVE, object);
            remove.put("conflict_token", token);
            readOnly(findings, "MCP remove of the writer's object by the reader",
                reader.tool(service.tool(Role.REMOVE), remove));
        }

        Caller roleless = service.as(KitRealm.Identity.ROLELESS);
        String wrong = WireRules.refusal(service.rest(roleless, Role.CREATE, visible.with(Bindings.fresh())).send(),
            404, "NOT_FOUND");
        if (wrong != null) {
            findings.add("REST create by the identity without a permission of the service", wrong + "; a caller "
                + "that holds no permission of the service sees no scope of it (REQ-0017)");
        }

        Answer listed = service.rest(writer, Role.LIST, visible).query("page_size", 200).send();
        if (listed.body().contains(create.unique())) {
            findings.add("the scope after the refused calls", "a listing holds the title the reader sent");
        }
        if (!token.equals(String.valueOf(service.rest(writer, Role.READ, object).send().at("conflict_token")))) {
            findings.add("the writer's object after the refused calls", "it changed or is gone");
        }
        findings.assertNoneAdmittingNoDeparture("a caller with read permissions only is refused a write with "
                + "SCOPE_READ_ONLY 403, and a caller with no permission of the service finds no scope",
            "Map a caller whose permissions of the service are read permissions only to SCOPE_READ_ONLY, any other "
                + "lacking permission to ROLE_INSUFFICIENT, and no permission at all to NOT_FOUND (C8.7, "
                + "REQ-0017).");
    }

    private static void readOnly(Findings findings, String what, Answer answer) {
        String wrong = WireRules.refusal(answer, 403, "SCOPE_READ_ONLY");
        if (wrong != null) {
            findings.add(what, wrong + "; the reader's permissions in the scope are read permissions only");
        } else {
            beyond(findings, what, answer.map());
        }
    }

    private static void readOnly(Findings findings, String what, McpResult result) {
        String wrong = WireRules.refusal(result, "SCOPE_READ_ONLY");
        if (wrong != null) {
            findings.add(what, wrong + "; the reader's permissions in the scope are read permissions only");
        } else {
            beyond(findings, what, result.structured());
        }
    }

    private static void beyond(Findings findings, String what, Map<String, Object> envelope) {
        if (!(envelope.get("message") instanceof String message) || message.isBlank()) {
            findings.add(what, "the refusal carries no message");
        }
        if (envelope.get("data") instanceof Map<?, ?> data) {
            Set<?> members = new java.util.TreeSet<>(data.keySet());
            members.remove("attempted");
            if (!members.isEmpty()) {
                findings.add(what, "data carries " + members + " beside attempted; the row SCOPE_READ_ONLY of C8.7 "
                    + "names no member");
            }
        }
    }
}
