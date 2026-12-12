/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.tenancyconfig.good.tenancy;

import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.event.Observes;

/** The start check: it refuses the start without the tenant. */
public class TenancyConfigurationGuard {
    void onStart(@Observes StartupEvent event) {
        // The check reads fixture.tenant-id and refuses an absent value.
    }
}
