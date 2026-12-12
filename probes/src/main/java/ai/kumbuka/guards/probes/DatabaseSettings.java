/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.statics.ProbeSettings;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * What a probe of the database family reads from the guard profile beside
 * what it derives from the catalogue of the database the image migrated.
 *
 * <pre>
 * settings:
 *   Database:
 *     schemas: memory                 # optional; default the service name
 *     binding: app.tenant_id          # optional; the session variable the policies read (C19.4)
 *     tenantColumn: tenant_id         # optional; the column that names a row's tenant (C19.4)
 *     history: flyway_schema_history  # optional; the migration history table in one of the schemas
 *     runtimeRole: kumbuka_memory     # optional; derived from the service's sessions
 *     migratorRole: kumbuka_memory_migrator  # optional; derived from the migration history
 * </pre>
 *
 * <p>The roles are derived: the runtime role from the sessions the service
 * keeps open in its database, the migrator from {@code installed_by} of the
 * migration history. A profile names a role only to state which one it
 * expects; a derived role that differs is a finding, never a correction. Which
 * tables are not tenant-bound is no setting: such a table is a departure,
 * declared under {@code exceptions} with its reason, and reported by the probe
 * that meets it.
 *
 * @param schemas      the schemas the service's migrations create and own
 * @param binding      the session variable of the tenant binding
 * @param tenantColumn the column of a tenant-bound table that names the tenant of a row
 * @param history      the name of the migration history table
 * @param runtimeRole  the runtime role the profile expects, where it names one
 * @param migratorRole the migrating role the profile expects, where it names one
 */
public record DatabaseSettings(List<String> schemas, String binding, String tenantColumn, String history,
                               Optional<String> runtimeRole, Optional<String> migratorRole) {

    /** The section of the profile. */
    public static final String SECTION = "Database";

    private static final Pattern IDENTIFIER = Pattern.compile("[a-z_][a-z0-9_]{0,62}");
    private static final Pattern VARIABLE = Pattern.compile("[a-z_][a-z0-9_]*\\.[a-z_][a-z0-9_]*");

    public DatabaseSettings {
        schemas = List.copyOf(schemas);
    }

    /** The settings of {@code profile}, refused where a key is unknown or a name is out of form. */
    public static DatabaseSettings of(GuardProfile profile) {
        ProbeSettings section = ProbeSettings.of(profile, SECTION, "schemas", "binding", "tenantColumn", "history",
            "runtimeRole", "migratorRole");
        List<String> schemas = section.list("schemas", List.of(profile.service()));
        if (schemas.isEmpty()) {
            throw new IllegalStateException("settings.Database.schemas names no schema; name the schemas the "
                + "service's migrations create, separated by commas");
        }
        schemas.forEach(schema -> identifier("schemas", schema));
        String binding = section.string("binding", "app.tenant_id");
        if (!VARIABLE.matcher(binding).matches()) {
            throw new IllegalStateException("settings.Database.binding is '" + binding + "', which is no custom "
                + "session variable; write it as <prefix>.<name> in lower case, for example app.tenant_id");
        }
        String tenantColumn = identifier("tenantColumn", section.string("tenantColumn", "tenant_id"));
        String history = identifier("history", section.string("history", "flyway_schema_history"));
        Optional<String> runtimeRole = section.optional("runtimeRole").map(role -> identifier("runtimeRole", role));
        Optional<String> migratorRole = section.optional("migratorRole").map(role -> identifier("migratorRole", role));
        if (runtimeRole.isPresent() && runtimeRole.equals(migratorRole)) {
            throw new IllegalStateException("settings.Database names " + runtimeRole.get() + " as the runtime role and "
                + "as the migrator; C19.4 asks for two roles, so name each");
        }
        return new DatabaseSettings(schemas, binding, tenantColumn, history, runtimeRole, migratorRole);
    }

    private static String identifier(String key, String value) {
        if (!IDENTIFIER.matcher(value).matches()) {
            throw new IllegalStateException("settings.Database." + key + " names '" + value + "', which is no plain "
                + "identifier of PostgreSQL; write it in lower case with letters, digits and underscores");
        }
        return value;
    }
}
