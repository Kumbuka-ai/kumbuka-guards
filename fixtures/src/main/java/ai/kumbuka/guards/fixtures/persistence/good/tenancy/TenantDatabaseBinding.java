/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.persistence.good.tenancy;

import jakarta.persistence.EntityManager;

/** Binds the tenant on the connection: one of the two classes C17.1 admits to the access API. */
public class TenantDatabaseBinding {

    private final EntityManager entities;

    public TenantDatabaseBinding(EntityManager entities) {
        this.entities = entities;
    }

    public void bind(String tenant) {
        entities.createNativeQuery("SELECT set_config('app.tenant_id', ?, true)").setParameter(1, tenant);
    }
}
