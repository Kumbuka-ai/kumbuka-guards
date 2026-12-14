/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.probes.KitContainers;
import ai.kumbuka.guards.probes.ServiceDatabase;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The helper {@code kumbuka_probe.write_copy}, on which RowLevelSecurityProbe
 * and FailClosedProbe judge, against a table that carries an identity column
 * and a generated column ({@code GENERATED ALWAYS AS (...) STORED}): under
 * forced row level security the copy is refused by the policy, and without a
 * policy it is written, with the generated column computed by its expression.
 * A copy that names the generated column is refused with 428C9 before the
 * policy is asked, and the probes could not judge. Needs Docker; stands down
 * without it.
 */
@Testcontainers(disabledWithoutDocker = true)
class WriteCopyRedProofIT {

    private static final String BINDING = "probe.tenant";
    private static final String A = "tenant-a";
    private static final String B = "tenant-b";
    private static final String RUNTIME = "copy_runtime";

    @Container
    private static final PostgreSQLContainer POSTGRES =
        new PostgreSQLContainer(DockerImageName.parse(KitContainers.POSTGRES_IMAGE));

    @BeforeAll
    static void lay_down_the_tables() throws SQLException {
        try (Connection connection = superuser(); Statement statement = connection.createStatement()) {
            ServiceDatabase.installHelpers(connection);
            statement.execute("CREATE ROLE " + RUNTIME + " LOGIN PASSWORD 'kit-test-only' NOSUPERUSER NOBYPASSRLS");
            statement.execute("CREATE SCHEMA copies");
            statement.execute("GRANT USAGE ON SCHEMA copies TO " + RUNTIME);
            for (String table : new String[] {"bound", "open"}) {
                statement.execute("CREATE TABLE copies." + table + " (id bigint GENERATED ALWAYS AS IDENTITY, "
                    + "tenant text NOT NULL, body text NOT NULL, "
                    + "body_length integer GENERATED ALWAYS AS (length(body)) STORED)");
                statement.execute("GRANT SELECT, INSERT ON copies." + table + " TO " + RUNTIME);
                statement.execute("INSERT INTO copies." + table + " (tenant, body) VALUES ('" + A + "', 'eleven char')");
            }
            statement.execute("ALTER TABLE copies.bound ENABLE ROW LEVEL SECURITY");
            statement.execute("ALTER TABLE copies.bound FORCE ROW LEVEL SECURITY");
            statement.execute("CREATE POLICY bound_tenant ON copies.bound "
                + "USING (tenant = current_setting('" + BINDING + "', true)) "
                + "WITH CHECK (tenant = current_setting('" + BINDING + "', true))");
        }
    }

    @Test
    void a_copy_under_a_foreign_binding_is_refused_by_the_policy() throws SQLException {
        assertThat(writeCopy("bound", A, A, B)).as("a row of tenant B written under the binding of tenant A")
            .startsWith("42501 ").contains("row-level security");
    }

    @Test
    void a_copy_under_the_empty_binding_is_refused_by_the_policy() throws SQLException {
        assertThat(writeCopy("bound", A, "", A)).as("a row of tenant A written under the empty binding")
            .startsWith("42501 ").contains("row-level security");
    }

    @Test
    void a_copy_without_a_policy_is_written_with_the_generated_column_computed() throws SQLException {
        try (Connection connection = runtime()) {
            connection.setAutoCommit(false);
            assertThat(writeCopy(connection, "open", A, A, B)).isEqualTo("written 1");
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT id, body, body_length FROM copies.open WHERE tenant = ?")) {
                statement.setString(1, B);
                try (ResultSet rows = statement.executeQuery()) {
                    assertThat(rows.next()).as("the copy of tenant B").isTrue();
                    assertThat(rows.getLong("id")).as("the identity, copied over the system value").isEqualTo(1);
                    assertThat(rows.getInt("body_length")).as("the generated column, computed by its expression")
                        .isEqualTo(rows.getString("body").length()).isEqualTo(11);
                }
            }
            connection.rollback();
        }
    }

    private static String writeCopy(String table, String from, String under, String tenant) throws SQLException {
        try (Connection connection = runtime()) {
            connection.setAutoCommit(false);
            try {
                return writeCopy(connection, table, from, under, tenant);
            } finally {
                connection.rollback();
            }
        }
    }

    private static String writeCopy(Connection connection, String table, String from, String under, String tenant)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT kumbuka_probe.write_copy('copies', ?, 'tenant', ?, ?, ?, ?)")) {
            statement.setString(1, table);
            statement.setString(2, BINDING);
            statement.setString(3, from);
            statement.setString(4, under);
            statement.setString(5, tenant);
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                return rows.getString(1);
            }
        }
    }

    private static Connection superuser() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private static Connection runtime() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), RUNTIME, "kit-test-only");
    }
}
