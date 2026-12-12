/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.unminted.bad.surface;

import java.util.UUID;

/** A verb surface that answers a reference the log never saw. */
public class VerbSurface {
    public Refusal fail() {
        return Refusal.unexpected(UUID.randomUUID().toString());
    }
}
