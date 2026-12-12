/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import io.agroal.api.AgroalDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The notes, the scope directory and the idempotency ledger of the fixture
 * service, in plain JDBC under the tenant the service is bound to. Every
 * transaction binds that tenant first, transaction-local, under
 * {@code app.tenant_id}, which the policies of the schema read (C19.4).
 */
@ApplicationScoped
public class Store {

    /** One note as the store keeps it. */
    public record Note(long id, String scope, String title, String body, Instant createdAt, Instant updatedAt) {
    }

    /** A scope the caller sees: its id, whether it is locked, and whether the caller may only read in it. */
    public record Scope(UUID id, boolean locked, boolean readOnly) {
    }

    /** One spent idempotency key. */
    public record Spent(String fingerprint, String scope, long id, Instant firstSeenAt) {
    }

    /** Work inside one transaction. */
    @FunctionalInterface
    public interface Work<T> {
        T in(Connection connection) throws SQLException;
    }

    private final AgroalDataSource data;
    private final UUID tenant;
    private final Defect defect;

    public Store(AgroalDataSource data, @ConfigProperty(name = "fixture.tenant-id") String tenant,
                 @ConfigProperty(name = "fixture.defect", defaultValue = "none") String defect) {
        this.data = data;
        this.tenant = UUID.fromString(tenant);
        this.defect = Defect.of(defect);
    }

    public UUID tenant() {
        return tenant;
    }

    /** Runs {@code work} in one transaction, with the tenant bound, committed where it returns. */
    public <T> T transaction(Work<T> work) {
        try (Connection connection = data.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement bind =
                         connection.prepareStatement("SELECT set_config('app.tenant_id', ?, true)")) {
                    bind.setString(1, tenant.toString());
                    bind.executeQuery().close();
                }
                T result = work.in(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("the store failed", e);
        }
    }

    /** The scope {@code slug} where the subject sees it in this service's tenant. */
    public Optional<Scope> visibleScope(Connection connection, String slug, String subject) throws SQLException {
        boolean open = defect == Defect.SCOPE_OPEN;
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT d.id, d.locked, a.permission = 'read' FROM scope_directory d JOIN scope_access a "
                    + "ON a.slug = d.slug AND a.tenant_id = d.tenant_id "
                    + "WHERE d.slug = ? AND d.tenant_id = ? AND (a.subject = ? OR ?) "
                    + "ORDER BY a.permission DESC LIMIT 1")) {
            statement.setString(1, slug);
            statement.setObject(2, tenant);
            statement.setString(3, subject);
            statement.setBoolean(4, open);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next()
                    ? Optional.of(new Scope(rows.getObject(1, UUID.class), rows.getBoolean(2), rows.getBoolean(3)))
                    : Optional.empty();
            }
        }
    }

    public Note insert(Connection connection, String scope, String title, String body, Instant at) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO note (tenant_id, scope, title, body, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?) "
                    + "RETURNING id")) {
            statement.setObject(1, tenant);
            statement.setString(2, scope);
            statement.setString(3, title);
            statement.setString(4, body);
            statement.setTimestamp(5, Timestamp.from(at));
            statement.setTimestamp(6, Timestamp.from(at));
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                return new Note(rows.getLong(1), scope, title, body, at, at);
            }
        }
    }

    public Optional<Note> find(Connection connection, String scope, long id, boolean forUpdate) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id, scope, title, body, created_at, updated_at FROM note WHERE tenant_id = ? AND scope = ? "
                    + "AND id = ?" + (forUpdate ? " FOR UPDATE" : ""))) {
            statement.setObject(1, tenant);
            statement.setString(2, scope);
            statement.setLong(3, id);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(note(rows)) : Optional.empty();
            }
        }
    }

    public void update(Connection connection, Note note) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE note SET title = ?, body = ?, updated_at = ? WHERE tenant_id = ? AND id = ?")) {
            statement.setString(1, note.title());
            statement.setString(2, note.body());
            statement.setTimestamp(3, Timestamp.from(note.updatedAt()));
            statement.setObject(4, tenant);
            statement.setLong(5, note.id());
            statement.executeUpdate();
        }
    }

    public void delete(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "DELETE FROM note WHERE tenant_id = ? AND id = ?")) {
            statement.setObject(1, tenant);
            statement.setLong(2, id);
            statement.executeUpdate();
        }
    }

    /** At most {@code limit} notes of {@code scope} after the id {@code after}, in the order of their ids. */
    public List<Note> page(Connection connection, String scope, long after, int limit) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id, scope, title, body, created_at, updated_at FROM note WHERE tenant_id = ? AND scope = ? "
                    + "AND id > ? ORDER BY id LIMIT ?")) {
            statement.setObject(1, tenant);
            statement.setString(2, scope);
            statement.setLong(3, after);
            statement.setInt(4, limit);
            List<Note> notes = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    notes.add(note(rows));
                }
            }
            return notes;
        }
    }

    /** The key {@code key} the caller spent within 24 hours of {@code now}; older keys of the caller are removed. */
    public Optional<Spent> spent(Connection connection, String caller, String key, Instant now) throws SQLException {
        try (PreparedStatement expired = connection.prepareStatement(
                "DELETE FROM idempotency_key WHERE tenant_id = ? AND caller = ? AND first_seen_at < ?")) {
            expired.setObject(1, tenant);
            expired.setString(2, caller);
            expired.setTimestamp(3, Timestamp.from(now.minus(24, ChronoUnit.HOURS)));
            expired.executeUpdate();
        }
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT fingerprint, scope, note_id, first_seen_at FROM idempotency_key "
                    + "WHERE tenant_id = ? AND caller = ? AND key = ? FOR UPDATE")) {
            statement.setObject(1, tenant);
            statement.setString(2, caller);
            statement.setString(3, key);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next()
                    ? Optional.of(new Spent(rows.getString(1), rows.getString(2), rows.getLong(3),
                        rows.getTimestamp(4).toInstant()))
                    : Optional.empty();
            }
        }
    }

    public void spend(Connection connection, String caller, String key, String fingerprint, Note note, Instant now)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO idempotency_key (tenant_id, caller, key, fingerprint, scope, note_id, first_seen_at) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            statement.setObject(1, tenant);
            statement.setString(2, caller);
            statement.setString(3, key);
            statement.setString(4, fingerprint);
            statement.setString(5, note.scope());
            statement.setLong(6, note.id());
            statement.setTimestamp(7, Timestamp.from(now));
            statement.executeUpdate();
        }
    }

    private static Note note(ResultSet rows) throws SQLException {
        return new Note(rows.getLong(1), rows.getString(2), rows.getString(3), rows.getString(4),
            rows.getTimestamp(5).toInstant(), rows.getTimestamp(6).toInstant());
    }
}
