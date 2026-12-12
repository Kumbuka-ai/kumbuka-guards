/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.cataloguegate.good.surface;

import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.event.Observes;

/** The start check of the catalogue. */
public class RefusalCatalogueGuard {
    void onStart(@Observes StartupEvent event) {
        // Refuses the start where a code lacks a message or a remedy.
    }
}
