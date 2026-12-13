/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.copies.repository;

import ai.kumbuka.guards.copies.tenancy.TenantBound;
import ai.kumbuka.guards.copies.tenancy.TenantContext;
import ai.kumbuka.guards.copies.tenancy.TenantDatabaseBinding;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

import java.util.UUID;

/**
 * A transaction that asks to carry a second tenant: bound to the caller's
 * tenant by the interceptor, it binds another tenant and asks the binding to
 * set it, as a programming error inside one transaction would.
 */
@ApplicationScoped
@TenantBound
public class Rebinding {

    @Inject
    EntityManager em;

    @Inject
    TenantContext context;

    @Inject
    TenantDatabaseBinding binding;

    /**
     * What the attempt came to.
     *
     * @param refusal          the message of the refusal, or null where the binding took the second tenant
     * @param settingAfterward the setting the policies read, in the same transaction after the attempt
     */
    public record Attempt(String refusal, String settingAfterward) {
    }

    /** Asks the transaction this bean opens, bound to the caller's tenant, to carry {@code second} as well. */
    @Transactional
    public Attempt bindASecondTenant(UUID second) throws Exception {
        String refusal = null;
        try (AutoCloseable ignored = context.bind(second)) {
            binding.bindCurrentTransaction();
        } catch (IllegalStateException refused) {
            refusal = refused.getMessage();
        }
        String setting = (String) em.createNativeQuery("SELECT current_setting('app.tenant_id', true)")
            .getSingleResult();
        return new Attempt(refusal, setting);
    }
}
