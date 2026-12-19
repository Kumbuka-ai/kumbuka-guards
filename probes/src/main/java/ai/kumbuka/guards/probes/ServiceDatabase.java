/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * The database the image of the service migrated at its start, as a probe of
 * the database family reads it from outside the service: as the superuser of
 * the database container, and as a role of the service assumed from there.
 *
 * <p>The probe reads what the image left behind -- roles and their
 * attributes, grants, policies, owners, the migration history -- from the
 * catalogue, and the rows a role sees under a tenant binding. It writes only
 * what a measurement needs, never into the service's tables beyond what the
 * probe fixture declares as its seed.
 *
 * <p>Every statement is a prepared statement with bound values. A role is
 * assumed with {@code set_config('role', ?, false)}, a binding set with
 * {@code set_config(?, ?, true)}, and a relation named in a query only through
 * {@code format('%I.%I', ...)} inside the database, so that no identifier and
 * no value is ever spliced into the text of a statement.
 */
public final class ServiceDatabase {

    /** Work on one connection of the probe. */
    @FunctionalInterface
    public interface Work<T> {
        T on(Connection connection) throws SQLException;
    }

    /** A table or a view of the database, by schema and name. */
    public record Relation(String schema, String name) implements Comparable<Relation> {

        /** {@code schema.name}, the form a profile and a finding name it in. */
        public String qualified() {
            return schema + "." + name;
        }

        @Override
        public int compareTo(Relation other) {
            return qualified().compareTo(other.qualified());
        }

        @Override
        public String toString() {
            return qualified();
        }
    }

    /**
     * The attributes of a role that decide what it may do beside its grants.
     *
     * @param name      the role
     * @param superuser {@code rolsuper}
     * @param bypassRls {@code rolbypassrls}
     * @param createRole {@code rolcreaterole}
     * @param createDb  {@code rolcreatedb}
     */
    public record RoleAttributes(String name, boolean superuser, boolean bypassRls, boolean createRole,
                                 boolean createDb) {

        /** Whether row level security binds the role at all: never for a superuser or a role with BYPASSRLS. */
        public boolean exemptFromRowLevelSecurity() {
            return superuser || bypassRls;
        }
    }

    /**
     * Row level security of a table as the catalogue states it.
     *
     * @param enabled  {@code relrowsecurity}
     * @param forced   {@code relforcerowsecurity}
     * @param policies the names of its policies
     * @param owner    the role that owns it
     */
    public record Security(boolean enabled, boolean forced, List<String> policies, String owner) {
    }

    private final String url;
    private final String username;
    private final String password;
    private final DatabaseSettings settings;
    private final Runnable stop;

    ServiceDatabase(String url, String username, String password, DatabaseSettings settings) {
        this(url, username, password, settings, null);
    }

    private ServiceDatabase(String url, String username, String password, DatabaseSettings settings, Runnable stop) {
        this.url = url;
        this.username = username;
        this.password = password;
        this.settings = settings;
        this.stop = stop;
    }

    /** The same database, whose container {@link #close()} stops: the database of an attempt the probe owns. */
    ServiceDatabase stoppedWith(Runnable stopper) {
        return new ServiceDatabase(url, username, password, settings, stopper);
    }

    /** Stops the container of a database the probe owns; does nothing for a shared one. */
    void close() {
        if (stop != null) {
            stop.run();
        }
    }

    public DatabaseSettings settings() {
        return settings;
    }

    /** {@code work} on a fresh connection as the superuser of the database container, committed where it returns. */
    public <T> T asSuperuser(Work<T> work) {
        try (Connection connection = DriverManager.getConnection(url, username, password)) {
            connection.setAutoCommit(false);
            try {
                T result = work.on(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("the probe cannot work on the database of the service: " + e.getMessage(),
                e);
        }
    }

    /**
     * {@code work} as {@code role}, assumed by the superuser for the session, so
     * that the role's own attributes and grants decide, and in one transaction
     * that is rolled back: what the probe sees as a role it never keeps.
     */
    public <T> T as(String role, Work<T> work) {
        return asSuperuser(connection -> {
            if (attributes(connection, role).isEmpty()) {
                throw new IllegalStateException("the role " + role + " does not exist in the database of the service");
            }
            try (PreparedStatement assume = connection.prepareStatement("SELECT set_config('role', ?, false)")) {
                assume.setString(1, role);
                assume.executeQuery().close();
            }
            try {
                return work.on(connection);
            } finally {
                connection.rollback();
                try (PreparedStatement reset = connection.prepareStatement("RESET ROLE")) {
                    reset.execute();
                }
            }
        });
    }

    /**
     * Binds {@code tenant} for the current transaction of {@code connection}
     * under the binding variable of the settings, transaction-local as C19.4
     * and ADR-0006 C9 ask; an empty text binds the empty value.
     */
    public void bind(Connection connection, String tenant) throws SQLException {
        try (PreparedStatement bind = connection.prepareStatement("SELECT set_config(?, ?, true)")) {
            bind.setString(1, settings.binding());
            bind.setString(2, tenant);
            bind.executeQuery().close();
        }
    }

    /** The rows of {@code relation} the current role sees on {@code connection}. */
    public static long count(Connection connection, Relation relation) throws SQLException {
        try (PreparedStatement count = connection.prepareStatement(
                "SELECT (xpath('/row/c/text()', query_to_xml(format('SELECT count(*) AS c FROM %I.%I', ?, ?), "
                    + "false, true, '')))[1]::text::bigint")) {
            count.setString(1, relation.schema());
            count.setString(2, relation.name());
            try (ResultSet rows = count.executeQuery()) {
                rows.next();
                return rows.getLong(1);
            }
        }
    }

    /** The rows of {@code relation} whose column {@code column} holds {@code value}, as the current role sees them. */
    public static long count(Connection connection, Relation relation, String column, String value)
            throws SQLException {
        try (PreparedStatement count = connection.prepareStatement(
                "SELECT (xpath('/row/c/text()', query_to_xml(format("
                    + "'SELECT count(*) AS c FROM %I.%I WHERE %I::text = %L', ?, ?, ?, ?), false, true, '')))[1]"
                    + "::text::bigint")) {
            count.setString(1, relation.schema());
            count.setString(2, relation.name());
            count.setString(3, column);
            count.setString(4, value);
            try (ResultSet rows = count.executeQuery()) {
                rows.next();
                return rows.getLong(1);
            }
        }
    }

    /** The attributes of {@code role}, where it exists. */
    public static Optional<RoleAttributes> attributes(Connection connection, String role) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT rolname, rolsuper, rolbypassrls, rolcreaterole, rolcreatedb FROM pg_roles WHERE rolname = ?")) {
            statement.setString(1, role);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next()
                    ? Optional.of(new RoleAttributes(rows.getString(1), rows.getBoolean(2), rows.getBoolean(3),
                        rows.getBoolean(4), rows.getBoolean(5)))
                    : Optional.empty();
            }
        }
    }

    /** The ordinary and partitioned tables of the service's schemas. */
    public List<Relation> tables(Connection connection) throws SQLException {
        return relations(connection, "SELECT n.nspname, c.relname FROM pg_class c JOIN pg_namespace n ON n.oid = "
            + "c.relnamespace WHERE c.relkind IN ('r', 'p') AND n.nspname = ANY (?) ORDER BY 1, 2");
    }

    /** The views and materialised views of the service's schemas. */
    public List<Relation> views(Connection connection) throws SQLException {
        return relations(connection, "SELECT n.nspname, c.relname FROM pg_class c JOIN pg_namespace n ON n.oid = "
            + "c.relnamespace WHERE c.relkind IN ('v', 'm') AND n.nspname = ANY (?) ORDER BY 1, 2");
    }

    private List<Relation> relations(Connection connection, String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setArray(1, connection.createArrayOf("text", settings.schemas().toArray()));
            List<Relation> relations = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    relations.add(new Relation(rows.getString(1), rows.getString(2)));
                }
            }
            return relations;
        }
    }

    /** The tables and views of every schema of the database but the system's own. */
    public static List<Relation> everyRelation(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT n.nspname, c.relname FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace "
                    + "WHERE c.relkind IN ('r', 'p', 'v', 'm') "
                    + "AND n.nspname NOT IN ('pg_catalog', 'information_schema') "
                    + "AND n.nspname NOT LIKE 'pg\\_%' ORDER BY 1, 2")) {
            List<Relation> relations = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    relations.add(new Relation(rows.getString(1), rows.getString(2)));
                }
            }
            return relations;
        }
    }

    /** Whether {@code relation} has a column {@code column}. */
    public static boolean hasColumn(Connection connection, Relation relation, String column) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM information_schema.columns WHERE table_schema = ? AND table_name = ? "
                    + "AND column_name = ?")) {
            statement.setString(1, relation.schema());
            statement.setString(2, relation.name());
            statement.setString(3, column);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }

    /** Row level security of the table {@code relation}. */
    public static Security security(Connection connection, Relation relation) throws SQLException {
        boolean enabled;
        boolean forced;
        String owner;
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT c.relrowsecurity, c.relforcerowsecurity, pg_get_userbyid(c.relowner) FROM pg_class c "
                    + "JOIN pg_namespace n ON n.oid = c.relnamespace WHERE n.nspname = ? AND c.relname = ?")) {
            statement.setString(1, relation.schema());
            statement.setString(2, relation.name());
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    throw new IllegalStateException("no relation " + relation + " in the database of the service");
                }
                enabled = rows.getBoolean(1);
                forced = rows.getBoolean(2);
                owner = rows.getString(3);
            }
        }
        List<String> policies = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT policyname FROM pg_policies WHERE schemaname = ? AND tablename = ? ORDER BY 1")) {
            statement.setString(1, relation.schema());
            statement.setString(2, relation.name());
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    policies.add(rows.getString(1));
                }
            }
        }
        return new Security(enabled, forced, policies, owner);
    }

    /** The owner of {@code relation}, and for a view whether it is read with the caller's rights (security_invoker). */
    public static Optional<String> owner(Connection connection, Relation relation) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT pg_get_userbyid(c.relowner) FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace "
                    + "WHERE n.nspname = ? AND c.relname = ?")) {
            statement.setString(1, relation.schema());
            statement.setString(2, relation.name());
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(rows.getString(1)) : Optional.empty();
            }
        }
    }

    /** Whether the view {@code relation} carries {@code security_invoker} (PostgreSQL 15 and later). */
    public static boolean securityInvoker(Connection connection, Relation relation) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT coalesce(bool_or(option = 'security_invoker=true' OR option = 'security_invoker=on' "
                    + "OR option = 'security_invoker=1'), false) FROM pg_class c JOIN pg_namespace n ON n.oid = "
                    + "c.relnamespace LEFT JOIN LATERAL unnest(c.reloptions) AS option ON true "
                    + "WHERE n.nspname = ? AND c.relname = ?")) {
            statement.setString(1, relation.schema());
            statement.setString(2, relation.name());
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() && rows.getBoolean(1);
            }
        }
    }

    /** The table privileges {@code role} holds on {@code relation}, by the catalogue, in the order of PRIVILEGES. */
    public static Set<String> privileges(Connection connection, String role, Relation relation) throws SQLException {
        Set<String> held = new LinkedHashSet<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT has_table_privilege(?, format('%I.%I', ?, ?), ?)")) {
            for (String privilege : PRIVILEGES) {
                statement.setString(1, role);
                statement.setString(2, relation.schema());
                statement.setString(3, relation.name());
                statement.setString(4, privilege);
                try (ResultSet rows = statement.executeQuery()) {
                    if (rows.next() && rows.getBoolean(1)) {
                        held.add(privilege);
                    }
                }
            }
        }
        return held;
    }

    /**
     * The roles of the cluster a grant can name and a policy binds: neither a
     * superuser, which every privilege is implied to, nor a predefined role of
     * PostgreSQL ({@code pg_*}).
     */
    public static List<String> grantableRoles(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT rolname FROM pg_roles WHERE NOT rolsuper AND rolname NOT LIKE 'pg\\_%' ORDER BY 1")) {
            List<String> roles = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    roles.add(rows.getString(1));
                }
            }
            return roles;
        }
    }

    /** The table privileges of PostgreSQL a grant can carry. */
    public static final List<String> PRIVILEGES =
        List.of("SELECT", "INSERT", "UPDATE", "DELETE", "TRUNCATE", "REFERENCES", "TRIGGER");

    /**
     * The roles the service's open sessions run under in its database, other
     * than the probe's own: the role its pool connects as.
     */
    public Set<String> sessionRoles(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT DISTINCT usename FROM pg_stat_activity WHERE datname = current_database() "
                    + "AND pid <> pg_backend_pid() AND usename IS NOT NULL AND usename <> ?")) {
            statement.setString(1, username);
            Set<String> roles = new TreeSet<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    roles.add(rows.getString(1));
                }
            }
            return roles;
        }
    }

    /** The superuser the probe connects as, which the service's sessions are told apart from. */
    public String superuser() {
        return username;
    }

    /**
     * The runtime role: the role the service's open sessions run under. Calls
     * the service first, as a caller would, so that its pool holds a session.
     * Fails loud where the sessions run under no role or under several, since a
     * probe cannot judge a role it cannot name.
     */
    public String runtimeRole(Runnable call) {
        call.run();
        Set<String> roles = asSuperuser(this::sessionRoles);
        if (roles.size() != 1) {
            throw new AssertionError("the service's sessions in its database run under " + roles + "; a probe of the "
                + "database family needs the one role its pool connects as");
        }
        return roles.iterator().next();
    }

    /** The roles {@code installed_by} names in the migration history, every row of it. */
    public Set<String> installers(Connection connection) throws SQLException {
        Relation history = history(connection);
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT (xpath('/row/r/text()', x))[1]::text FROM unnest(xpath('/table/row', query_to_xml("
                    + "format('SELECT DISTINCT installed_by AS r FROM %I.%I', ?, ?), false, false, ''))) AS x")) {
            statement.setString(1, history.schema());
            statement.setString(2, history.name());
            Set<String> installers = new TreeSet<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    installers.add(rows.getString(1));
                }
            }
            return installers;
        }
    }

    /**
     * The rows of the migration history: version (null for a repeatable
     * migration), whether it succeeded, and who installed it, in the order
     * they were applied.
     */
    public List<HistoryRow> historyRows(Connection connection) throws SQLException {
        Relation history = history(connection);
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT (xpath('/row/v/text()', x))[1]::text, (xpath('/row/s/text()', x))[1]::text, "
                    + "(xpath('/row/i/text()', x))[1]::text FROM unnest(xpath('/table/row', query_to_xml(format("
                    + "'SELECT version AS v, success AS s, installed_by AS i FROM %I.%I ORDER BY installed_rank', "
                    + "?, ?), false, false, ''))) AS x")) {
            statement.setString(1, history.schema());
            statement.setString(2, history.name());
            List<HistoryRow> rows = new ArrayList<>();
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    rows.add(new HistoryRow(result.getString(1), "true".equals(result.getString(2)),
                        result.getString(3)));
                }
            }
            return rows;
        }
    }

    /** One row of the migration history. */
    public record HistoryRow(String version, boolean success, String installedBy) {
    }

    /** The migration history table: the table of that name in one of the service's schemas. */
    public Relation history(Connection connection) throws SQLException {
        return tables(connection).stream().filter(t -> t.name().equals(settings.history())).findFirst()
            .orElseThrow(() -> new AssertionError("no table " + settings.history() + " in the schemas "
                + settings.schemas() + "; the image migrated no history there, or settings.Database names another "
                + "schema or history table"));
    }

    /** The owner of the schema {@code schema}. */
    public static Optional<String> schemaOwner(Connection connection, String schema) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT pg_get_userbyid(nspowner) FROM pg_namespace WHERE nspname = ?")) {
            statement.setString(1, schema);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(rows.getString(1)) : Optional.empty();
            }
        }
    }

    /** Whether {@code role} holds {@code privilege} (USAGE, CREATE) on the schema {@code schema}. */
    public static boolean schemaPrivilege(Connection connection, String role, String schema, String privilege)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT has_schema_privilege(?, ?, ?)")) {
            statement.setString(1, role);
            statement.setString(2, schema);
            statement.setString(3, privilege);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() && rows.getBoolean(1);
            }
        }
    }

    /** What {@code role} owns in the database outside the system's schemas: relations, sequences and schemas. */
    public static List<String> ownedBy(Connection connection, String role) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT n.nspname || '.' || c.relname FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace "
                    + "WHERE pg_get_userbyid(c.relowner) = ? AND c.relkind IN ('r', 'p', 'v', 'm', 'S') "
                    + "AND n.nspname NOT IN ('pg_catalog', 'information_schema') AND n.nspname NOT LIKE 'pg\\_%' "
                    + "UNION ALL SELECT 'schema ' || nspname FROM pg_namespace WHERE pg_get_userbyid(nspowner) = ? "
                    + "AND nspname NOT IN ('pg_catalog', 'information_schema', 'public') AND nspname NOT LIKE 'pg\\_%' "
                    + "ORDER BY 1")) {
            statement.setString(1, role);
            statement.setString(2, role);
            List<String> owned = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    owned.add(rows.getString(1));
                }
            }
            return owned;
        }
    }

    // ---------------------------------------------------------------------
    // The probe's own helpers, in a schema of the probe's own. Every
    // statement below is a constant; the identifiers a helper takes are
    // quoted inside the database with format('%I').
    // ---------------------------------------------------------------------

    /** The schema of the probe's helpers; it holds no table of the service and nothing the service reads. */
    public static final String PROBE_SCHEMA = "kumbuka_probe";

    private static final List<String> HELPERS = List.of(
        "CREATE SCHEMA IF NOT EXISTS kumbuka_probe",
        "GRANT USAGE ON SCHEMA kumbuka_probe TO PUBLIC",
        // A copy of one row the current role sees under one binding, written under another binding with
        // the tenant column set: the write a policy must refuse. Answers what happened, never raises. The
        // copy names every column but the generated ones, which PostgreSQL refuses a value for (428C9)
        // before it asks the policy; the names are quoted with format('%I') as the list is built.
        "CREATE OR REPLACE FUNCTION kumbuka_probe.write_copy(p_schema text, p_table text, p_column text, "
            + "p_binding text, p_from text, p_under text, p_tenant text) RETURNS text LANGUAGE plpgsql "
            + "SECURITY INVOKER AS $body$ DECLARE source jsonb; copied text; written bigint; BEGIN "
            + "PERFORM set_config(p_binding, p_from, true); "
            + "EXECUTE format('SELECT to_jsonb(x) FROM %I.%I x LIMIT 1', p_schema, p_table) INTO source; "
            + "IF source IS NULL THEN RETURN 'no row'; END IF; "
            + "SELECT string_agg(format('%I', a.attname), ', ' ORDER BY a.attnum) INTO copied "
            + "FROM pg_attribute a JOIN pg_class c ON c.oid = a.attrelid "
            + "JOIN pg_namespace n ON n.oid = c.relnamespace "
            + "WHERE n.nspname = p_schema AND c.relname = p_table AND a.attnum > 0 AND NOT a.attisdropped "
            + "AND a.attgenerated = ''; "
            + "PERFORM set_config(p_binding, p_under, true); "
            + "EXECUTE format('INSERT INTO %I.%I (', p_schema, p_table) || copied "
            + "|| ') OVERRIDING SYSTEM VALUE SELECT ' || copied "
            + "|| format(' FROM jsonb_populate_record(NULL::%I.%I, $1)', p_schema, p_table) "
            + "USING source || jsonb_build_object(p_column, p_tenant); "
            + "GET DIAGNOSTICS written = ROW_COUNT; RETURN 'written ' || written; "
            + "EXCEPTION WHEN OTHERS THEN RETURN SQLSTATE || ' ' || SQLERRM; END $body$",
        "CREATE OR REPLACE FUNCTION kumbuka_probe.revoke_all(p_role text, p_schema text, p_table text) RETURNS void "
            + "LANGUAGE plpgsql AS $body$ BEGIN "
            + "EXECUTE format('REVOKE ALL ON %I.%I FROM %I', p_schema, p_table, p_role); END $body$",
        "CREATE OR REPLACE FUNCTION kumbuka_probe.set_attribute(p_role text, p_attribute text) RETURNS void "
            + "LANGUAGE plpgsql AS $body$ BEGIN "
            + "IF p_attribute NOT IN ('SUPERUSER', 'BYPASSRLS', 'NOSUPERUSER NOBYPASSRLS') THEN "
            + "RAISE EXCEPTION 'no attribute the probe sets: %', p_attribute; END IF; "
            + "IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = p_role) THEN "
            + "EXECUTE format('CREATE ROLE %I LOGIN', p_role); END IF; "
            + "EXECUTE format('ALTER ROLE %I ' || p_attribute, p_role); END $body$",
        "CREATE OR REPLACE FUNCTION kumbuka_probe.admin_of(p_role text, p_member text) RETURNS void "
            + "LANGUAGE plpgsql AS $body$ BEGIN "
            + "IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = p_member) THEN "
            + "EXECUTE format('GRANT %I TO %I WITH ADMIN OPTION', p_role, p_member); END IF; END $body$",
        // A relation nobody is granted anything on: whatever role reads it without being refused is exempt.
        "CREATE TABLE IF NOT EXISTS kumbuka_probe.ungranted AS SELECT 1 AS n",
        "REVOKE ALL ON kumbuka_probe.ungranted FROM PUBLIC",
        "CREATE TABLE IF NOT EXISTS kumbuka_probe.witness (command_tag text, object_identity text, role text, "
            + "binding text, statement text, xact bigint, at timestamptz NOT NULL DEFAULT clock_timestamp())",
        "CREATE OR REPLACE FUNCTION kumbuka_probe.install_witness(p_binding text) RETURNS void LANGUAGE plpgsql "
            + "AS $body$ BEGIN "
            + "EXECUTE format($create$CREATE OR REPLACE FUNCTION kumbuka_probe.witness_ddl() RETURNS event_trigger "
            + "LANGUAGE plpgsql SECURITY DEFINER SET search_path = pg_catalog AS $fn$ DECLARE r record; BEGIN "
            + "FOR r IN SELECT * FROM pg_event_trigger_ddl_commands() LOOP BEGIN "
            + "INSERT INTO kumbuka_probe.witness (command_tag, object_identity, role, binding, statement, xact) VALUES "
            + "(r.command_tag, r.object_identity, session_user, current_setting(%L, true), current_query(), "
            + "txid_current()); "
            + "EXCEPTION WHEN OTHERS THEN NULL; END; END LOOP; END $fn$$create$, p_binding); "
            + "IF NOT EXISTS (SELECT 1 FROM pg_event_trigger WHERE evtname = 'kumbuka_probe_witness') THEN "
            + "CREATE EVENT TRIGGER kumbuka_probe_witness ON ddl_command_end "
            + "EXECUTE FUNCTION kumbuka_probe.witness_ddl(); END IF; END $body$");

    /** The statements that lay down the probe's helpers, each a constant. */
    static List<String> helpers() {
        return HELPERS;
    }

    /** Lays down the probe's helpers, as the superuser; idempotent. */
    public void installHelpers() {
        asSuperuser(connection -> {
            installHelpers(connection);
            return null;
        });
    }

    /** Lays down the probe's helpers on {@code connection}, which must be the superuser's; idempotent. */
    public static void installHelpers(Connection connection) throws SQLException {
        try (java.sql.Statement statement = connection.createStatement()) {
            for (String helper : HELPERS) {
                statement.execute(helper);
            }
        }
    }

    /**
     * Tries, as the current role, to write a copy of one row of
     * {@code relation} it sees bound to {@code from}, bound to {@code under}
     * (the empty text for no tenant) and with {@code tenant} in the tenant
     * column. Answers {@code written <n>}, {@code no row}, or the SQLSTATE and
     * message of the refusal; a refusal by a policy or a missing grant is
     * {@code 42501}. Nothing stays: the caller's transaction is rolled back.
     */
    public String writeCopy(Connection connection, Relation relation, String from, String under, String tenant)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT kumbuka_probe.write_copy(?, ?, ?, ?, ?, ?, ?)")) {
            statement.setString(1, relation.schema());
            statement.setString(2, relation.name());
            statement.setString(3, settings.tenantColumn());
            statement.setString(4, settings.binding());
            statement.setString(5, from);
            statement.setString(6, under);
            statement.setString(7, tenant);
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                return rows.getString(1);
            }
        }
    }

    /** The tables of the service's schemas that carry the tenant column: the tenant-bound tables. */
    public List<Relation> tenantBound(Connection connection) throws SQLException {
        List<Relation> bound = new ArrayList<>();
        for (Relation table : tables(connection)) {
            if (hasColumn(connection, table, settings.tenantColumn())) {
                bound.add(table);
            }
        }
        return bound;
    }

    /** The rows of {@code relation} the current role sees with {@code tenant} bound, the empty text for none. */
    public long countBound(Connection connection, Relation relation, String tenant) throws SQLException {
        bind(connection, tenant);
        return count(connection, relation);
    }

    /** The rows of {@code relation} of each tenant, as the superuser counts them past every policy. */
    public long rowsOf(Connection connection, Relation relation, String tenant) throws SQLException {
        return count(connection, relation, settings.tenantColumn(), tenant);
    }

    /** Revokes every privilege of {@code role} on {@code relation}, as the superuser. */
    public static void revokeAll(Connection connection, String role, Relation relation) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT kumbuka_probe.revoke_all(?, ?, ?)")) {
            statement.setString(1, role);
            statement.setString(2, relation.schema());
            statement.setString(3, relation.name());
            statement.executeQuery().close();
        }
    }

    /**
     * Gives {@code role} the attribute {@code attribute} -- {@code SUPERUSER},
     * {@code BYPASSRLS}, or {@code NOSUPERUSER NOBYPASSRLS} -- creating it as a
     * login role where it does not exist yet, as the superuser.
     */
    public static void setAttribute(Connection connection, String role, String attribute) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT kumbuka_probe.set_attribute(?, ?)")) {
            statement.setString(1, role);
            statement.setString(2, attribute);
            statement.executeQuery().close();
        }
    }

    /** Makes {@code member} an administrator of {@code role}, where the member exists, as the superuser. */
    public static void adminOf(Connection connection, String role, String member) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT kumbuka_probe.admin_of(?, ?)")) {
            statement.setString(1, role);
            statement.setString(2, member);
            statement.executeQuery().close();
        }
    }

    /**
     * Installs the witness of the migrations: an event trigger that records,
     * for every DDL command any role runs, the command, its object, the role,
     * the value of the binding variable at that moment, the statement as the
     * client sent it and the transaction it ran in.
     */
    public void installWitness(Connection connection) throws SQLException {
        installHelpers(connection);
        try (PreparedStatement statement = connection.prepareStatement("SELECT kumbuka_probe.install_witness(?)")) {
            statement.setString(1, settings.binding());
            statement.executeQuery().close();
        }
    }

    /**
     * One DDL command the witness recorded: the statement is the text the
     * client sent ({@code current_query()}), the transaction its identifier.
     */
    public record Witnessed(String commandTag, String objectIdentity, String role, String binding, String statement,
                            long transaction) {
    }

    /** What the witness recorded, in order. */
    public static List<Witnessed> witnessed(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT command_tag, object_identity, role, binding, statement, xact FROM kumbuka_probe.witness "
                    + "ORDER BY at")) {
            List<Witnessed> witnessed = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    witnessed.add(new Witnessed(rows.getString(1), rows.getString(2), rows.getString(3),
                        rows.getString(4), rows.getString(5), rows.getLong(6)));
                }
            }
            return witnessed;
        }
    }
}
