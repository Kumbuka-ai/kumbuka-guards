/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.copies.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

/** The session setting the policies read, in a transaction that binds nothing: no {@code @TenantBound}. */
@ApplicationScoped
public class SessionSetting {

    @Inject
    EntityManager em;

    /** The setting as an unbound transaction on the pool's one connection sees it. */
    @Transactional
    public String unbound() {
        return (String) em.createNativeQuery("SELECT current_setting('app.tenant_id', true)").getSingleResult();
    }
}
