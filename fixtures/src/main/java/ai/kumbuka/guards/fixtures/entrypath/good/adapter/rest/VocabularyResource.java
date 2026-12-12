/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.entrypath.good.adapter.rest;

import ai.kumbuka.guards.fixtures.entrypath.good.surface.AdministrationSurface;

/** The REST adapter of the administration surface. */
public class VocabularyResource {
    private final AdministrationSurface administration = new AdministrationSurface();

    public String statuses(String scope) {
        return administration.statuses(scope);
    }
}
