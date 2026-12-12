/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.permissions.bad.domain;

import ai.kumbuka.guards.fixtures.permissions.ScopePermission;
import ai.kumbuka.guards.fixtures.permissions.ScopelessPermission;
import io.quarkus.security.PermissionsAllowed;

/** A gate wrong in every way the probe exists for, and right in one. */
public class NoteService {

    @PermissionsAllowed(value = "fixture.note.read", permission = ScopePermission.class, params = "scope")
    public String read(String scope) {
        return scope;
    }

    @PermissionsAllowed(value = "fixture.note.read", permission = ScopePermission.class, params = "scope")
    public String update(String scope) {
        return scope;
    }

    @PermissionsAllowed(value = "fixture.note.withdraw:none", permission = ScopelessPermission.class)
    public String withdraw(String scope) {
        return scope;
    }

    @PermissionsAllowed(value = {"fixture.note.read", "fixture.note.update"}, permission = ScopePermission.class,
        params = "scope")
    public String both(String scope) {
        return scope;
    }

    @PermissionsAllowed(value = "memory.entry.read", permission = ScopePermission.class, params = "scope")
    public String foreign(String scope) {
        return scope;
    }

    public String freshVerb(String scope) {
        return scope;
    }

    static String notAVerb(String scope) {
        return scope;
    }
}
