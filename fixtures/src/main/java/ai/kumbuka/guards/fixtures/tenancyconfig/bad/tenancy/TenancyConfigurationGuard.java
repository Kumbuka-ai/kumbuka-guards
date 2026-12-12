/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.tenancyconfig.bad.tenancy;

/** A start check that nothing runs at the start. */
public class TenancyConfigurationGuard {
    public void check(String tenant) {
        if (tenant == null) {
            throw new IllegalStateException("fixture.tenant-id is not set");
        }
    }
}
