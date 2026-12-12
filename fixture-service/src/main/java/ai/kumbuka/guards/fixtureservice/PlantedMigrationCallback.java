/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.fixtureservice.tenancy.TenantMigrationCallback;
import org.eclipse.microprofile.config.ConfigProvider;
import org.flywaydb.core.api.callback.Callback;
import org.flywaydb.core.api.callback.Context;
import org.flywaydb.core.api.callback.Event;

/**
 * The migration callback the fixture service registers in
 * {@code quarkus.flyway.callbacks}: the copy of the canonical
 * {@link TenantMigrationCallback}, which binds the tenant before each migration,
 * transaction-local (C18.1, C19.4); with the defect {@code callback-unbound}
 * switched on, nothing. The defect stays here and out of the copy, which is
 * the canonical source's and is changed nowhere.
 */
public class PlantedMigrationCallback implements Callback {

    private final TenantMigrationCallback canonical = new TenantMigrationCallback();

    @Override
    public boolean supports(Event event, Context context) {
        return canonical.supports(event, context);
    }

    @Override
    public boolean canHandleInTransaction(Event event, Context context) {
        return canonical.canHandleInTransaction(event, context);
    }

    @Override
    public void handle(Event event, Context context) {
        if (Defect.of(ConfigProvider.getConfig().getOptionalValue("fixture.defect", String.class).orElse("none"))
                == Defect.CALLBACK_UNBOUND) {
            return;
        }
        canonical.handle(event, context);
    }

    @Override
    public String getCallbackName() {
        return "tenant binding";
    }
}
