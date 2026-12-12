/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.surface;

/** The refusal of grammar and transport (C8.1). */
public class SurfaceException extends RuntimeException {
    private final RefusalCode code;

    public SurfaceException(RefusalCode code) {
        this.code = code;
    }

    public RefusalCode code() {
        return code;
    }
}
