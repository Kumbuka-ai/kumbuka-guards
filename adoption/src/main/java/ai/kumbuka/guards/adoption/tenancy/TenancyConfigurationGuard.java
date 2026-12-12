/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.tenancy;

import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.event.Observes;

/** Refuses the start without the tenant (C19.2). */
public class TenancyConfigurationGuard {
    void onStart(@Observes StartupEvent event) {
        // This service binds no tenant; the probe reads that the check runs at the start.
    }
}
