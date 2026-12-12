/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.copies;

import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.UUID;

/**
 * The database of the runtime tests of the canonical sources: a PostgreSQL 16
 * with the two roles the platform creates for a service -- a migrator that
 * owns the schema and is no superuser and carries no BYPASSRLS, and the
 * runtime role the pool connects as -- so that row level security binds both,
 * as it does in a deployment (C19.4).
 */
public class CopiesDatabase implements QuarkusTestResourceLifecycleManager {

    /** The tenant the application under test is configured for. */
    public static final UUID TENANT = UUID.fromString("00000000-0000-0000-0000-00000000c0b1");

    static final String MIGRATOR = "copies_migrator";
    static final String RUNTIME = "kumbuka_copies";
    private static final String MIGRATOR_PASSWORD = "kit-test-only-migrator";
    private static final String RUNTIME_PASSWORD = "kit-test-only-runtime";

    private static PostgreSQLContainer postgres;

    @Override
    public Map<String, String> start() {
        postgres = new PostgreSQLContainer(DockerImageName.parse("postgres:16"));
        postgres.start();
        try (Connection admin = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(),
                postgres.getPassword()); Statement st = admin.createStatement()) {
            st.execute("CREATE ROLE " + MIGRATOR + " LOGIN NOSUPERUSER NOBYPASSRLS PASSWORD '" + MIGRATOR_PASSWORD + "'");
            st.execute("CREATE ROLE " + RUNTIME + " LOGIN NOSUPERUSER NOBYPASSRLS PASSWORD '" + RUNTIME_PASSWORD + "'");
            st.execute("CREATE SCHEMA copies AUTHORIZATION " + MIGRATOR);
        } catch (SQLException e) {
            throw new IllegalStateException("cannot lay down the roles of the runtime tests", e);
        }
        return Map.of(
            "quarkus.datasource.jdbc.url", postgres.getJdbcUrl(),
            "quarkus.datasource.username", RUNTIME,
            "quarkus.datasource.password", RUNTIME_PASSWORD,
            "quarkus.flyway.jdbc-url", postgres.getJdbcUrl(),
            "quarkus.flyway.username", MIGRATOR,
            "quarkus.flyway.password", MIGRATOR_PASSWORD,
            "copies.tenant-id", TENANT.toString());
    }

    @Override
    public void stop() {
        if (postgres != null) {
            postgres.stop();
        }
    }

    /** How many notes titled {@code title} the runtime role reads with {@code tenant} bound, past the ORM. */
    public static long notesUnder(UUID tenant, String title) throws SQLException {
        try (Connection c = DriverManager.getConnection(postgres.getJdbcUrl(), RUNTIME, RUNTIME_PASSWORD)) {
            c.setAutoCommit(false);
            try (PreparedStatement bind = c.prepareStatement("SELECT set_config('app.tenant_id', ?, true)")) {
                bind.setString(1, tenant.toString());
                bind.execute();
            }
            try (PreparedStatement st = c.prepareStatement("SELECT count(*) FROM copies.note WHERE title = ?")) {
                st.setString(1, title);
                try (ResultSet rs = st.executeQuery()) {
                    rs.next();
                    return rs.getLong(1);
                } finally {
                    c.rollback();
                }
            }
        }
    }
}
