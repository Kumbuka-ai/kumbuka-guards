/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.refusalcatch.bad.tenancy;

/** The tenancy aspect, catching broadly around a call. */
public class TenantBinding {
    public void around(Runnable call) {
        try {
            call.run();
        } catch (final Exception unbound) {
            throw new IllegalStateException("unbound");
        }
    }
}
