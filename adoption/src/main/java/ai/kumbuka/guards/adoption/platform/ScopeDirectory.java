/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.platform;

/** The platform's directory of the scopes a caller sees. */
public class ScopeDirectory {
    public boolean knows(String scope) {
        return !scope.isBlank();
    }
}
