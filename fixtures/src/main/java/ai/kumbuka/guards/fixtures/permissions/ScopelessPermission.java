/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.permissions;

import java.security.BasicPermission;

/** The stand-in of the binding's permission over no scope. */
public final class ScopelessPermission extends BasicPermission {
    public ScopelessPermission(String name) {
        super(name);
    }
}
