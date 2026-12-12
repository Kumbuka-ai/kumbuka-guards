/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import org.eclipse.microprofile.config.ConfigProvider;
import org.flywaydb.core.api.callback.Callback;
import org.flywaydb.core.api.callback.Context;
import org.flywaydb.core.api.callback.Event;

import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * Binds the tenant of the fixture service before each migration,
 * transaction-local, so that a migration meets the policies as the service
 * does (C18.1, C19.4). Registered in {@code quarkus.flyway.callbacks}; Flyway
 * creates it, so it reads its configuration itself.
 */
public class TenantMigrationCallback implements Callback {

    @Override
    public boolean supports(Event event, Context context) {
        return event == Event.BEFORE_EACH_MIGRATE;
    }

    @Override
    public boolean canHandleInTransaction(Event event, Context context) {
        return true;
    }

    @Override
    public void handle(Event event, Context context) {
        var config = ConfigProvider.getConfig();
        if (Defect.of(config.getOptionalValue("fixture.defect", String.class).orElse("none"))
                == Defect.CALLBACK_UNBOUND) {
            return;
        }
        String tenant = config.getValue("fixture.tenant-id", String.class);
        try (PreparedStatement bind = context.getConnection()
                .prepareStatement("SELECT set_config('app.tenant_id', ?, true)")) {
            bind.setString(1, tenant);
            bind.executeQuery().close();
        } catch (SQLException e) {
            throw new IllegalStateException("the tenant cannot be bound before the migration", e);
        }
    }

    @Override
    public String getCallbackName() {
        return "tenant binding";
    }
}
