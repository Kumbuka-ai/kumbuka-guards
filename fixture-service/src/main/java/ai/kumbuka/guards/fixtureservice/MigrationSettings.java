/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import io.quarkus.flyway.FlywayConfigurationCustomizer;
import jakarta.inject.Singleton;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.flywaydb.core.api.configuration.FluentConfiguration;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The placeholders of the fixture service's migrations: the runtime role the
 * grants name, whether the migrations check the attributes of the migrator and
 * of the runtime role, how the view over the notes is read, and the defect a
 * red proof plants in the schema. Without a defect the migrations keep every
 * rule the probes check; a defect of the schema is planted by the migrations
 * themselves, so that the probes meet it in the database the image migrated.
 */
@Singleton
public class MigrationSettings implements FlywayConfigurationCustomizer {

    private final String runtime;
    private final Defect defect;

    public MigrationSettings(@ConfigProperty(name = "quarkus.datasource.username") String runtime,
                             @ConfigProperty(name = "fixture.defect", defaultValue = "none") String defect) {
        this.runtime = runtime;
        this.defect = Defect.of(defect);
    }

    @Override
    public void customize(FluentConfiguration configuration) {
        Map<String, String> placeholders = new LinkedHashMap<>();
        placeholders.put("runtime", runtime);
        placeholders.put("check_runtime", String.valueOf(defect != Defect.RUNTIME_ATTRIBUTE_UNCHECKED));
        placeholders.put("check_migrator",
            String.valueOf(defect != Defect.MIGRATOR_UNCHECKED && defect != Defect.VIEW_DEFINER));
        placeholders.put("view_invoker", String.valueOf(defect != Defect.VIEW_DEFINER));
        placeholders.put("planted_defect", planted());
        configuration.placeholders(placeholders);
        if (defect == Defect.COLD_START) {
            configuration.createSchemas(false);
        }
    }

    private String planted() {
        return switch (defect) {
            case RLS_NOT_FORCED -> "ALTER TABLE note NO FORCE ROW LEVEL SECURITY;";
            case BINDING_OPEN -> "CREATE POLICY note_unbound_read ON note FOR SELECT "
                + "USING (NULLIF(current_setting('app.tenant_id', true), '') IS NULL);";
            case TABLE_UNBOUND -> "CREATE TABLE note_cache (scope text NOT NULL, title text NOT NULL);";
            case GRANT_EXCESS -> "GRANT TRUNCATE ON note TO \"" + runtime + "\";";
            default -> "SELECT 1;";
        };
    }
}
