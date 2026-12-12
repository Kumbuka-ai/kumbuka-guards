/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.binding;

import java.security.BasicPermission;

/**
 * The stand-in of the security library's permission over a scope, which a
 * service takes as a dependency: outside the base package, so no probe
 * judges it as a class of the service.
 */
public final class ScopePermission extends BasicPermission {
    public ScopePermission(String name) {
        super(name);
    }
}
