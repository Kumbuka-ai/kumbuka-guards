/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.surface;

/** The declaration of the verbs, and the only place a verb's name comes from. */
public final class SurfaceDeclaration {

    /** The one verb of this service. */
    static final VerbName READ = VerbName.of("read");

    private SurfaceDeclaration() {
    }
}
