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

/**
 * A cursor one tenant received opens nothing for another tenant (C9.1 with
 * ADR-0049: a cursor is bound to the technical identity of its scope, which is
 * a scope of one tenant; C19.4).
 *
 * <p>Two containers of the same image share one database: the service bound to
 * the tenant of the kit, and a second one bound to the other tenant and the
 * issuer of its realm. The writer lists the visible scope a page at a time on
 * the first and receives a cursor. The member of the other tenant lists, on the
 * second, the scope it sees there ({@code scopes.invisible}, which the writer
 * does not see) with that cursor, on REST and MCP: the answer is
 * {@code CURSOR_FOREIGN}, 400 on REST, and carries no object. As a control, the
 * member's own cursor of that scope opens its next page on the second service,
 * so that the refusal is told apart from a listing that fails anyway.
 *
 * <p>Admits no declared departure: a cursor binds its tenant in every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class ForeignTenantCursorProbe {

    @Test
    void a_cursor_of_one_tenant_opens_nothing_for_another(GuardProfile profile, ServiceUnderTest service) {
        Findings findings = Findings.of(profile, ForeignTenantCursorProbe.class, "C9.1");
        Caller writer = service.writer();
        Bindings visible = Bindings.in(service.fixture().scopes().visible());
        service.create(writer, visible);
        service.create(writer, visible.with(Bindings.fresh()));
        String cursor = cursor(service, writer, visible);

        ServiceUnderTest other = service.otherTenant();
        Caller member = other.as(KitRealm.Identity.OTHER);
        Bindings theirs = Bindings.in(service.fixture().scopes().invisible());
        other.create(member, theirs);
        other.create(member, theirs.with(Bindings.fresh()));
        String own = cursor(other, member, theirs);
        if (own == null) {
            findings.add("control on the service of the other tenant", "a page of one object of "
                + theirs.scope() + " handed the member of the other tenant no next_cursor, so the probe cannot judge");
        } else {
            Answer next = other.rest(member, Role.LIST, theirs).query("page_size", 1).query("after", own).send();
            if (next.status() != 200) {
                findings.add("control on the service of the other tenant", "the member's own cursor answered " + next
                    + ", so a refusal of a foreign cursor cannot be told from a listing that fails anyway");
            }
        }
        if (cursor == null) {
            findings.add("cursor of the tenant of the kit", "a page of one object of " + visible.scope() + " handed "
                + "the writer no next_cursor, so the probe cannot judge");
        } else {
            Answer rest = other.rest(member, Role.LIST, theirs).query("page_size", 1).query("after", cursor).send();
            String wrong = WireRules.refusal(rest, 400, "CURSOR_FOREIGN");
            if (wrong != null || rest.at("objects") != null) {
                findings.add("REST list on the service of the other tenant with a cursor of the tenant of the kit",
                    (wrong == null ? "answered " + rest : wrong) + "; a cursor binds the tenant it was handed in");
            }
            Map<String, Object> arguments = other.arguments(Role.LIST, theirs);
            arguments.put("page_size", 1);
            arguments.put("after", cursor);
            McpResult mcp = member.tool(other.tool(Role.LIST), arguments);
            wrong = WireRules.refusal(mcp, "CURSOR_FOREIGN");
            if (wrong != null) {
                findings.add("MCP list on the service of the other tenant with a cursor of the tenant of the kit",
                    wrong + "; a cursor binds the tenant it was handed in");
            }
        }
        findings.assertNoneAdmittingNoDeparture("a cursor one tenant received opens nothing for another tenant",
            "Bind the cursor to the technical identity of its scope and to its query, and refuse a cursor of another "
                + "tenant's scope with CURSOR_FOREIGN (C9.1, ADR-0049).");
    }

    /** The next_cursor of the first page of one object of {@code bindings}' scope, as {@code caller} lists it. */
    private static String cursor(ServiceUnderTest service, Caller caller, Bindings bindings) {
        Answer first = service.rest(caller, Role.LIST, bindings).query("page_size", 1).send();
        return first.text("next_cursor");
    }
}
