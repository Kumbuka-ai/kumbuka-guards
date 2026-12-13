/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.copies.tenancy;

import ai.kumbuka.guards.copies.CopiesDatabase;
import ai.kumbuka.guards.copies.repository.NoteRepository;
import ai.kumbuka.guards.copies.repository.Rebinding;
import ai.kumbuka.guards.copies.repository.SessionSetting;
import io.quarkus.hibernate.orm.PersistenceUnitExtension;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The tenancy template in the Quarkus runtime, against a PostgreSQL with
 * forced row level security and the roles of a deployment: the cases of
 * {@code tenancy/TenantBindingEdgeCaseIT} of memory, worklist and dispatch
 * that only a running application and a database decide. The other cases of
 * that test are {@link TenantBindingEdgeCaseTest}.
 *
 * <p>Needs Docker: where no daemon is configured the class stands down and is
 * reported as skipped, never as passed ({@code DockerReachable}). The CI of
 * the kit runs it.
 */
@QuarkusTest
@QuarkusTestResource(value = CopiesDatabase.class, restrictToAnnotatedClass = true)
@EnabledIf(value = "ai.kumbuka.guards.copies.DockerReachable#configured",
    disabledReason = "no Docker daemon is configured; the CI of the kit runs these tests")
class TenantBindingEdgeCaseIT {

    @Inject TenantContext tenantContext;
    @Inject TenantDatabaseBinding binding;
    @Inject NoteRepository notes;
    @Inject SessionSetting setting;
    @Inject Rebinding rebinding;
    // The qualifier tells this bean apart from the service's own resolver SPI,
    // which shares its simple name.
    @Inject @PersistenceUnitExtension HibernateTenantResolver hibernateResolver;

    /**
     * memory, worklist, dispatch: a write through the ORM carries the bound
     * tenant, and a read reads back what it wrote under that tenant and
     * nothing under another.
     */
    @Test
    void the_orm_read_is_scoped_to_the_bound_tenant() throws Exception {
        UUID tenant = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        String title = "written under " + tenant;

        try (AutoCloseable ignored = tenantContext.bind(tenant)) {
            assertThat(notes.write(title)).as("the ORM wrote the bound tenant").isEqualTo(tenant.toString());
            assertThat(notes.count(title)).isEqualTo(1);
        }
        try (AutoCloseable ignored = tenantContext.bind(other)) {
            assertThat(notes.count(title)).as("the ORM under another tenant reads none of it").isZero();
        }
        assertThat(CopiesDatabase.notesUnder(tenant, title))
            .as("the write carried the bound tenant: read back under it by the runtime role, past the ORM")
            .isEqualTo(1);
        assertThat(CopiesDatabase.notesUnder(other, title))
            .as("RED STATE, observed: under another tenant the same read finds nothing, so the one above was the "
                + "tenant's row")
            .isZero();
    }

    /**
     * The binding inside a transaction the runtime opens: the interceptor runs
     * after the transaction is open and binds the tenant, and the binding ends
     * with the transaction, so the next transaction on the same connection
     * sees none.
     */
    @Test
    void the_binding_holds_inside_the_transaction_and_ends_with_it() throws Exception {
        UUID tenant = UUID.randomUUID();

        try (AutoCloseable ignored = tenantContext.bind(tenant)) {
            assertThat(notes.boundSetting()).isEqualTo(tenant.toString());
        }
        assertThat(setting.unbound())
            .as("the pool has one connection; a binding that outlived its transaction would be read here")
            .isNullOrEmpty();
    }

    /**
     * A second, different tenant in a transaction the runtime opened is
     * refused, and PostgreSQL still holds the first: the setting the policies
     * read, read in the same transaction after the attempt, is the tenant the
     * transaction was bound to first. Afterwards the binding ends with the
     * transaction as always.
     */
    @Test
    void a_second_tenant_in_one_transaction_is_refused_and_the_database_keeps_the_first() throws Exception {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        Rebinding.Attempt attempt;
        try (AutoCloseable ignored = tenantContext.bind(first)) {
            attempt = rebinding.bindASecondTenant(second);
        }

        assertThat(attempt.refusal())
            .as("RED STATE, observed in the checks before the refusal: the binding took the second tenant without "
                + "a refusal")
            .contains("tenant rebinding inside one transaction refused");
        assertThat(attempt.settingAfterward()).as("PostgreSQL still holds the first tenant")
            .isEqualTo(first.toString());
        assertThat(setting.unbound()).as("and the binding still ends with its transaction").isNullOrEmpty();
    }

    /** memory, worklist, dispatch: outside a transaction the binding is skipped, under the real registry. */
    @Test
    void binding_outside_a_transaction_is_skipped_rather_than_failing() {
        assertThat(binding.isBoundOnCurrentTransaction()).isFalse();

        binding.bindCurrentTransaction();

        assertThat(binding.isBoundOnCurrentTransaction()).isFalse();
    }

    /** memory, worklist, dispatch: the resolver Hibernate asks reports the bound tenant, and no default. */
    @Test
    void the_hibernate_resolver_reports_the_bound_tenant_and_offers_no_default() throws Exception {
        UUID tenant = UUID.randomUUID();

        assertThat(hibernateResolver.getDefaultTenantId()).isNull();
        try (AutoCloseable ignored = tenantContext.bind(tenant)) {
            assertThat(hibernateResolver.resolveTenantId()).isEqualTo(tenant.toString());
        }
        assertThat(hibernateResolver.resolveTenantId()).isEqualTo(CopiesDatabase.TENANT.toString());
    }

    /**
     * The migration callback bound the configured tenant before a migration
     * carrying DML: the row the second migration wrote under forced row level
     * security is the configured tenant's.
     */
    @Test
    void the_migration_callback_bound_the_configured_tenant() throws Exception {
        assertThat(CopiesDatabase.notesUnder(CopiesDatabase.TENANT, "seeded by a migration")).isEqualTo(1);
        assertThat(CopiesDatabase.notesUnder(UUID.randomUUID(), "seeded by a migration")).isZero();
    }
}
