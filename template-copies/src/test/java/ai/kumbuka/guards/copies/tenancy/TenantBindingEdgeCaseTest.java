/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.copies.tenancy;

import ai.kumbuka.guards.copies.LogLines;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.transaction.Status;
import jakarta.transaction.Synchronization;
import jakarta.transaction.TransactionSynchronizationRegistry;
import org.flywaydb.core.api.callback.Event;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The paths the tenancy template takes when something is wrong, each a
 * decision to fail loudly rather than to carry on with a plausible-looking
 * value: an unbind out of order, a binding with no transaction to hold it, a
 * resolver that answered null.
 *
 * <p>The cases of {@code tenancy/TenantBindingEdgeCaseIT} of memory, worklist
 * and dispatch, which carried the same eleven cases, run once here against the
 * canonical sources. Ten of them are decidable without a running application:
 * the classes are constructed as the container constructs them, and the
 * transaction registry answers as JTA specifies it answers without a
 * transaction (an {@link IllegalStateException}). The eleventh, a read through
 * the ORM under a bound tenant, and the binding inside a transaction the
 * runtime opens, need Quarkus and a PostgreSQL: {@code TenantBindingEdgeCaseIT}
 * of this module, run in the CI of the kit.
 */
class TenantBindingEdgeCaseTest {

    private static final UUID CONFIGURED = UUID.fromString("00000000-0000-0000-0000-00000000000c");

    private final ThreadLocalTenantContext tenantContext = context(() -> CONFIGURED);

    // -----------------------------------------------------------------------
    // The bind stack
    // -----------------------------------------------------------------------

    @Test
    void binding_a_null_tenant_is_refused() {
        assertThatThrownBy(() -> tenantContext.bind(null))
            .as("a null tenant would put the stack into a state where current() cannot distinguish 'nothing "
                + "bound' from 'bound to nothing'")
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("must not be null");
    }

    @Test
    void binds_nest_and_the_innermost_one_wins() throws Exception {
        UUID outer = UUID.randomUUID();
        UUID inner = UUID.randomUUID();

        try (AutoCloseable ignoredOuter = tenantContext.bind(outer)) {
            assertThat(tenantContext.current()).isEqualTo(outer);
            try (AutoCloseable ignoredInner = tenantContext.bind(inner)) {
                assertThat(tenantContext.current())
                    .as("a nested bind must take effect, or a scoped override silently operates under its "
                        + "caller's tenant")
                    .isEqualTo(inner);
            }
            assertThat(tenantContext.current()).as("and closing it must restore the outer one exactly")
                .isEqualTo(outer);
        }
    }

    @Test
    void an_unbind_out_of_order_fails_loudly() {
        AutoCloseable outer = tenantContext.bind(UUID.randomUUID());
        AutoCloseable inner = tenantContext.bind(UUID.randomUUID());

        assertThatThrownBy(outer::close)
            .as("an out-of-order unbind must fail rather than repair itself, because the repair leaves a foreign "
                + "tenant bound on a thread that will be reused")
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("out of order");

        // The refusal must not have spent the handle: unwinding in the right
        // order now has to work, or the first tenant stays on the thread.
        closeQuietly(inner);
        closeQuietly(outer);
        assertThat(tenantContext.current())
            .as("after unwinding in the correct order the stack must be empty again, so the resolver answers")
            .isEqualTo(CONFIGURED);
    }

    /** The owner of a frame empties the thread whatever is left on it and in whatever order. */
    @Test
    void clearing_the_thread_drops_every_binding_and_spends_every_open_handle() {
        AutoCloseable outer = tenantContext.bind(UUID.randomUUID());
        AutoCloseable inner = tenantContext.bind(UUID.randomUUID());

        tenantContext.clearThread();

        assertThat(tenantContext.current()).as("nothing is bound any more, so the resolver answers")
            .isEqualTo(CONFIGURED);
        assertThatThrownBy(inner::close).isInstanceOf(IllegalStateException.class).hasMessageContaining("out of order");
        assertThatThrownBy(outer::close).isInstanceOf(IllegalStateException.class).hasMessageContaining("out of order");
        assertThat(tenantContext.current()).isEqualTo(CONFIGURED);
    }

    @Test
    void closing_the_same_handle_twice_is_a_no_op() throws Exception {
        UUID enclosing = UUID.randomUUID();
        try (AutoCloseable ignored = tenantContext.bind(enclosing)) {
            AutoCloseable handle = tenantContext.bind(UUID.randomUUID());
            handle.close();
            handle.close();

            assertThat(tenantContext.current())
                .as("a repeated close must not consume somebody else's binding")
                .isEqualTo(enclosing);
        }
        assertThat(tenantContext.current()).isEqualTo(CONFIGURED);
    }

    @Test
    void with_nothing_bound_the_resolver_answers() {
        assertThat(tenantContext.current()).as("the bottom of the stack is the configured resolver")
            .isEqualTo(CONFIGURED);
    }

    /** The resolver's contract is never null; one that answers null is refused, not passed on. */
    @Test
    void a_resolver_that_answers_null_is_refused() {
        ThreadLocalTenantContext broken = context(() -> null);

        assertThatThrownBy(broken::current)
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("TenantResolver returned null");
    }

    // -----------------------------------------------------------------------
    // The database binding
    // -----------------------------------------------------------------------

    @Test
    void binding_outside_a_transaction_is_skipped_rather_than_failing() {
        Registry registry = new Registry(false);
        Statements statements = new Statements();
        TenantDatabaseBinding binding = binding(registry, statements);

        assertThat(binding.isBoundOnCurrentTransaction()).as("no transaction is open, so nothing can be bound to one")
            .isFalse();

        binding.bindCurrentTransaction();

        assertThat(binding.isBoundOnCurrentTransaction())
            .as("and the call must not have invented a binding out of thin air").isFalse();
        assertThat(statements.executed).as("no statement without a transaction to hold it").isEmpty();
    }

    /**
     * Inside a transaction the tenant is bound once, transaction-local, as a
     * parameter; a second call is a no-op, and the record is cleared when the
     * transaction completes.
     */
    @Test
    void binding_inside_a_transaction_sets_the_tenant_once_and_transaction_local() {
        Registry registry = new Registry(true);
        Statements statements = new Statements();
        TenantDatabaseBinding binding = binding(registry, statements);

        binding.bindCurrentTransaction();
        binding.bindCurrentTransaction();

        assertThat(statements.executed).containsExactly(
            "SELECT set_config('app.tenant_id', :v, true) [v=" + CONFIGURED + "]");
        assertThat(binding.isBoundOnCurrentTransaction()).isTrue();

        registry.complete();
        assertThat(binding.isBoundOnCurrentTransaction()).as("the record ends with its transaction").isFalse();
    }

    /**
     * A second tenant in one transaction can only be a programming error: it is
     * logged as one and refused, and the transaction keeps its first tenant, the
     * setting not run a second time.
     */
    @Test
    void a_second_tenant_in_one_transaction_is_logged_and_refused() throws Exception {
        Registry registry = new Registry(true);
        Statements statements = new Statements();
        TenantDatabaseBinding binding = binding(registry, statements);
        binding.bindCurrentTransaction();
        UUID second = UUID.randomUUID();

        List<RuntimeException> refused = new ArrayList<>();
        try (AutoCloseable ignored = tenantContext.bind(second)) {
            assertThat(LogLines.of(TenancyLog.class, () -> {
                try {
                    binding.bindCurrentTransaction();
                } catch (IllegalStateException e) {
                    refused.add(e);
                }
            }))
                .extracting(LogLines::text)
                .containsExactly("tenant rebinding inside one transaction: " + CONFIGURED + " -> " + second);
        }
        assertThat(statements.executed)
            .as("RED STATE, observed: before the refusal a second set_config ran and the transaction changed tenant")
            .containsExactly("SELECT set_config('app.tenant_id', :v, true) [v=" + CONFIGURED + "]");
        assertThat(refused).as("the second tenant is refused, not taken").singleElement()
            .extracting(Throwable::getMessage).asString()
            .contains("tenant rebinding inside one transaction refused");

        binding.bindCurrentTransaction();
        assertThat(statements.executed).as("the first tenant again is still a no-op").hasSize(1);
    }

    /**
     * Only the answer JTA specifies for "no transaction" is taken for one. Any
     * other failure of the registry propagates, rather than leaving the
     * transaction unbound behind a quiet return.
     */
    @Test
    void a_registry_that_fails_otherwise_is_not_taken_for_a_missing_transaction() {
        TransactionSynchronizationRegistry failing = registry((method, args) -> {
            throw new UnsupportedOperationException("the registry is broken");
        });
        TenantDatabaseBinding binding = binding(failing, new Statements());

        assertThatThrownBy(binding::bindCurrentTransaction).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(binding::isBoundOnCurrentTransaction).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void the_hibernate_resolver_offers_no_default_tenant() {
        HibernateTenantResolver hibernateResolver = new HibernateTenantResolver();
        hibernateResolver.context = tenantContext;

        assertThat(hibernateResolver.getDefaultTenantId())
            .as("a default here would be the one value that makes an unbound session look like a legitimate one")
            .isNull();
    }

    @Test
    void the_hibernate_resolver_reports_the_bound_tenant() throws Exception {
        HibernateTenantResolver hibernateResolver = new HibernateTenantResolver();
        hibernateResolver.context = tenantContext;
        UUID tenant = UUID.randomUUID();

        try (AutoCloseable ignored = tenantContext.bind(tenant)) {
            assertThat(hibernateResolver.resolveTenantId())
                .as("the ORM filter and the database policy must read the same value")
                .isEqualTo(tenant.toString());
        }
        assertThat(hibernateResolver.resolveTenantId()).isEqualTo(CONFIGURED.toString());
    }

    // -----------------------------------------------------------------------
    // Callback registration surface
    // -----------------------------------------------------------------------

    @Test
    void the_callback_answers_for_its_own_event_and_no_other() {
        // The no-argument constructor, as the Flyway extension instantiates it:
        // a constructor that grew a dependency would break here, not at boot.
        var migration = new TenantMigrationCallback();

        assertThat(migration.supports(Event.BEFORE_EACH_MIGRATE, null)).isTrue();
        for (Event other : Event.values()) {
            if (other != Event.BEFORE_EACH_MIGRATE) {
                assertThat(migration.supports(other, null))
                    .as("a callback that answered for %s would run its statement at a time it was never written for",
                        other)
                    .isFalse();
            }
        }
    }

    // -----------------------------------------------------------------------
    // The tenant-id converter, whose null branches carry the nullable column
    // -----------------------------------------------------------------------

    @Test
    void the_tenant_id_converter_carries_null_in_both_directions() {
        var converter = new StringUuidConverter();
        UUID tenant = UUID.randomUUID();

        assertThat(converter.convertToDatabaseColumn(tenant.toString())).isEqualTo(tenant);
        assertThat(converter.convertToEntityAttribute(tenant)).isEqualTo(tenant.toString());
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThat(converter.convertToEntityAttribute(null)).isNull();
    }

    // -----------------------------------------------------------------------

    private static ThreadLocalTenantContext context(TenantResolver resolver) {
        ThreadLocalTenantContext context = new ThreadLocalTenantContext();
        context.resolver = resolver;
        return context;
    }

    private TenantDatabaseBinding binding(TransactionSynchronizationRegistry registry, Statements statements) {
        TenantDatabaseBinding binding = new TenantDatabaseBinding();
        binding.context = tenantContext;
        binding.txReg = registry;
        binding.em = statements.entityManager();
        return binding;
    }

    private static void closeQuietly(AutoCloseable handle) {
        try {
            handle.close();
        } catch (Exception ignored) {
            // Best effort: this is cleanup after a deliberately broken unwind.
        }
    }

    @FunctionalInterface
    private interface Answer {
        Object answer(String method, Object[] args);
    }

    private static TransactionSynchronizationRegistry registry(Answer answer) {
        return (TransactionSynchronizationRegistry) Proxy.newProxyInstance(
            TenantBindingEdgeCaseTest.class.getClassLoader(), new Class<?>[] {TransactionSynchronizationRegistry.class},
            (proxy, method, args) -> answer.answer(method.getName(), args));
    }

    /** A transaction registry as JTA specifies it, with or without a transaction. */
    private static final class Registry implements TransactionSynchronizationRegistry {

        private final boolean active;
        private final Map<Object, Object> resources = new HashMap<>();
        private final List<Synchronization> synchronizations = new ArrayList<>();

        Registry(boolean active) {
            this.active = active;
        }

        void complete() {
            synchronizations.forEach(s -> s.afterCompletion(Status.STATUS_COMMITTED));
        }

        private void requireTransaction() {
            if (!active) {
                throw new IllegalStateException("no transaction is active");
            }
        }

        @Override
        public Object getTransactionKey() {
            return active ? this : null;
        }

        @Override
        public void putResource(Object key, Object value) {
            requireTransaction();
            resources.put(key, value);
        }

        @Override
        public Object getResource(Object key) {
            requireTransaction();
            return resources.get(key);
        }

        @Override
        public void registerInterposedSynchronization(Synchronization sync) {
            requireTransaction();
            synchronizations.add(sync);
        }

        @Override
        public int getTransactionStatus() {
            return active ? Status.STATUS_ACTIVE : Status.STATUS_NO_TRANSACTION;
        }

        @Override
        public void setRollbackOnly() {
            requireTransaction();
        }

        @Override
        public boolean getRollbackOnly() {
            requireTransaction();
            return false;
        }
    }

    /** The native statements an entity manager was asked to run, with their parameters. */
    private static final class Statements {

        final List<String> executed = new ArrayList<>();

        EntityManager entityManager() {
            return (EntityManager) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] {EntityManager.class}, (proxy, method, args) -> {
                    if (!method.getName().equals("createNativeQuery") || args.length != 1) {
                        throw new UnsupportedOperationException(method.getName());
                    }
                    return query((String) args[0]);
                });
        }

        private Query query(String sql) {
            Map<String, Object> parameters = new HashMap<>();
            return (Query) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {Query.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "setParameter" -> {
                        parameters.put((String) args[0], args[1]);
                        yield proxy;
                    }
                    case "getSingleResult" -> {
                        executed.add(sql + " " + parameters.entrySet().stream()
                            .map(e -> e.getKey() + "=" + e.getValue()).toList());
                        yield parameters.get("v");
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                });
        }
    }
}
