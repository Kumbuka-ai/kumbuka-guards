/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.surface;

import java.util.UUID;

/** The mint of the reference of an unexpected failure, which it logs with the failure (C8.3). */
public final class UnexpectedFailures {
    private UnexpectedFailures() {
    }

    public static UUID reference() {
        return UUID.randomUUID();
    }
}
