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
import ai.kumbuka.guards.probes.Bindings;
import ai.kumbuka.guards.probes.Caller;
import ai.kumbuka.guards.probes.ProbeFixture.Role;
import ai.kumbuka.guards.probes.ServiceExtension;
import ai.kumbuka.guards.probes.ServiceUnderTest;
import ai.kumbuka.guards.probes.WireRules;
import ai.kumbuka.guards.statics.Findings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * The permission is decided before the lock of a scope (C8.7, "Permission
 * before object rules"; C1.3).
 *
 * <p>In the locked scope the probe fixture names ({@code scopes.locked}), which
 * the writer and the reader of the kit realm both see: a create by the reader,
 * whose permissions there are read permissions only, answers the permission
 * refusal {@code SCOPE_READ_ONLY} 403, not {@code SCOPE_LOCKED}; a create by the
 * writer, who holds the write permission, answers {@code SCOPE_LOCKED} 409. Both
 * surfaces. Neither code is unreachable, and a caller lacking the permission
 * learns nothing of the lock.
 *
 * <p>A fixture that names no locked scope cannot be measured, and the probe
 * fails naming the key: every service reads the lock of a scope from the
 * platform. Admits no declared departure: C8.7 holds for every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class PermissionBeforeLockProbe {

    @Test
    void the_permission_is_decided_before_the_lock(GuardProfile profile, ServiceUnderTest service) {
        Findings findings = Findings.of(profile, PermissionBeforeLockProbe.class, "C8.7");
        String locked = service.fixture().scopes().locked().orElseThrow(() -> new AssertionError("the probe fixture "
            + "names no scopes.locked; name a locked scope the writer and the reader of the kit realm see"));
        Bindings bindings = Bindings.in(locked);
        Caller reader = service.reader();
        Caller writer = service.writer();

        String wrong = WireRules.refusal(service.rest(reader, Role.CREATE, bindings).send(), 403, "SCOPE_READ_ONLY");
        if (wrong != null) {
            findings.add("REST create by the reader in the locked scope", wrong + "; the reader lacks the permission, "
                + "which is decided before the lock");
        }
        wrong = WireRules.refusal(reader.tool(service.tool(Role.CREATE), service.arguments(Role.CREATE,
            bindings.with(Bindings.fresh()))), "SCOPE_READ_ONLY");
        if (wrong != null) {
            findings.add("MCP create by the reader in the locked scope", wrong + "; the reader lacks the permission, "
                + "which is decided before the lock");
        }
        wrong = WireRules.refusal(service.rest(writer, Role.CREATE, bindings.with(Bindings.fresh())).send(), 409,
            "SCOPE_LOCKED");
        if (wrong != null) {
            findings.add("REST create by the writer in the locked scope", wrong + "; the writer holds the permission, "
                + "and the lock refuses the write");
        }
        wrong = WireRules.refusal(writer.tool(service.tool(Role.CREATE), service.arguments(Role.CREATE,
            bindings.with(Bindings.fresh()))), "SCOPE_LOCKED");
        if (wrong != null) {
            findings.add("MCP create by the writer in the locked scope", wrong + "; the writer holds the permission, "
                + "and the lock refuses the write");
        }
        findings.assertNoneAdmittingNoDeparture("a caller lacking the permission is refused for it before the lock, "
                + "and a caller holding it is refused by the lock",
            "Decide the permission the call declares before the lock of the scope, and the lock after it, in "
                + "VerbSurface (C8.7, C1.3).");
    }
}
