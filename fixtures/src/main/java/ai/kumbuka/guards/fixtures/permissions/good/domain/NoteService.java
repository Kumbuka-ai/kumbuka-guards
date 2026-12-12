/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.permissions.good.domain;

import ai.kumbuka.guards.fixtures.permissions.ScopePermission;
import io.quarkus.security.PermissionsAllowed;

/** A gate whose every method checks the permission of its row over its scope. */
public class NoteService {

    @PermissionsAllowed(value = "fixture.note.read", permission = ScopePermission.class, params = "scope")
    public String read(String scope) {
        return scope;
    }

    @PermissionsAllowed(value = "fixture.note.update", permission = ScopePermission.class, params = "scope")
    public String update(String scope) {
        return scope;
    }

    private String helper(String scope) {
        return scope;
    }
}
