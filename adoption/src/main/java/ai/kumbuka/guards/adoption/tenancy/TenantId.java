/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.tenancy;

import java.util.UUID;

/** The tenant of the service, built from its configuration. */
public final class TenantId {

    private final UUID id;

    private TenantId(UUID id) {
        this.id = id;
    }

    static TenantId configured(UUID id) {
        return new TenantId(id);
    }

    @Override
    public String toString() {
        return id.toString();
    }
}
