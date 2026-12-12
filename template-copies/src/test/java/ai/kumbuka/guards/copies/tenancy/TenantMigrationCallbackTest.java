/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.copies.tenancy;

import ai.kumbuka.guards.copies.Configurations;
import ai.kumbuka.guards.copies.LogLines;
import org.flywaydb.core.api.callback.Context;
import org.flywaydb.core.api.callback.Event;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Before each migration the callback judges the tenant by the start check,
 * binds it transaction-local as a parameter, and leaves the line a deployment's
 * log is read for; without a usable tenant it binds nothing.
 *
 * <p>The witness that the binding holds for every statement of a real
 * migration is the black-box probe {@code isolation.MigrationCallbackWitnessProbe},
 * run against the fixture service, which carries this callback.
 */
class TenantMigrationCallbackTest {

    private static final String TENANT = "00000000-0000-0000-0000-0000000000aa";

    @Test
    void binds_the_configured_tenant_transaction_local_and_leaves_its_line() {
        List<String> statements = new ArrayList<>();
        Context context = context(statements);

        Configurations.ambient(Configurations.of(TenancyConfigurationGuard.TENANT_KEY, TENANT), () ->
            assertThat(LogLines.of(TenancyLog.class,
                    () -> new TenantMigrationCallback().handle(Event.BEFORE_EACH_MIGRATE, context)))
                .extracting(LogLines::text)
                .containsExactly(TenantMigrationCallback.FIRED_MARKER + ": app.tenant_id=" + TENANT
                    + " before a migration"));

        assertThat(statements).containsExactly("SELECT set_config('app.tenant_id', ?, true) [1=" + TENANT + "]");
    }

    @Test
    void without_a_usable_tenant_it_refuses_before_it_binds() {
        List<String> statements = new ArrayList<>();
        Context context = context(statements);

        Configurations.ambient(Configurations.of(TenancyConfigurationGuard.TENANT_KEY, ""), () ->
            assertThatThrownBy(() -> new TenantMigrationCallback().handle(Event.BEFORE_EACH_MIGRATE, context))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("'copies.tenant-id' is empty"));

        assertThat(statements).as("a migration that would run unbound is not bound to a guess").isEmpty();
    }

    private static Context context(List<String> statements) {
        Connection connection = (Connection) Proxy.newProxyInstance(TenantMigrationCallbackTest.class.getClassLoader(),
            new Class<?>[] {Connection.class}, (proxy, method, args) -> {
                if (!method.getName().equals("prepareStatement") || args.length != 1) {
                    throw new UnsupportedOperationException(method.getName());
                }
                return statement((String) args[0], statements);
            });
        return (Context) Proxy.newProxyInstance(TenantMigrationCallbackTest.class.getClassLoader(),
            new Class<?>[] {Context.class}, (proxy, method, args) -> {
                if (!method.getName().equals("getConnection")) {
                    throw new UnsupportedOperationException(method.getName());
                }
                return connection;
            });
    }

    private static PreparedStatement statement(String sql, List<String> statements) {
        List<String> parameters = new ArrayList<>();
        return (PreparedStatement) Proxy.newProxyInstance(TenantMigrationCallbackTest.class.getClassLoader(),
            new Class<?>[] {PreparedStatement.class}, (proxy, method, args) -> switch (method.getName()) {
                case "setString" -> {
                    parameters.add(args[0] + "=" + args[1]);
                    yield null;
                }
                case "execute" -> {
                    statements.add(sql + " " + parameters);
                    yield true;
                }
                case "close" -> null;
                default -> throw new UnsupportedOperationException(method.getName());
            });
    }
}
