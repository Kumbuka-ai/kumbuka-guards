/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.copies.repository;

import ai.kumbuka.guards.copies.domain.Note;
import ai.kumbuka.guards.copies.tenancy.TenantBound;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

/** The notes, through the ORM and under the tenant binding, as a service's repository reads its rows. */
@ApplicationScoped
@TenantBound
public class NoteRepository {

    @Inject
    EntityManager em;

    /** Writes a note under the bound tenant, and answers the tenant the ORM wrote. */
    @Transactional
    public String write(String title) {
        Note note = new Note(title);
        em.persist(note);
        em.flush();
        return note.tenantId();
    }

    /** How many notes titled {@code title} the ORM reads under the bound tenant. */
    @Transactional
    public long count(String title) {
        return em.createQuery("SELECT count(n) FROM Note n WHERE n.title = :title", Long.class)
            .setParameter("title", title).getSingleResult();
    }

    /** The session setting the policies read, inside a transaction this bean's binding opened. */
    @Transactional
    public String boundSetting() {
        return (String) em.createNativeQuery("SELECT current_setting('app.tenant_id', true)").getSingleResult();
    }
}
