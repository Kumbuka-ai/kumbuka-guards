/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes.isolation;

import ai.kumbuka.guards.probes.Bindings;
import ai.kumbuka.guards.probes.ProbeFixture.Role;
import ai.kumbuka.guards.probes.ServiceDatabase;
import ai.kumbuka.guards.probes.ServiceUnderTest;
import ai.kumbuka.guards.statics.Findings;

import java.sql.SQLException;
import java.util.Optional;
import java.util.Set;

/**
 * What the probes of this package share: the roles of the service as the
 * database shows them, and a measurement that turns a failing statement into a
 * finding instead of an error, so that one table the probe cannot read does not
 * hide what it finds on the others.
 */
final class Measured {

    private Measured() {
    }

    /** A measurement on the database that may fail. */
    @FunctionalInterface
    interface Measurement<T> {
        T run() throws SQLException;
    }

    /** The value of {@code measurement}, or empty with a finding at {@code target} where it fails. */
    static <T> Optional<T> of(Findings findings, String target, String what, Measurement<T> measurement) {
        try {
            return Optional.ofNullable(measurement.run());
        } catch (SQLException | RuntimeException e) {
            findings.add(target, what + " failed: " + rootMessage(e));
            return Optional.empty();
        }
    }

    /** The message of the innermost cause, which names what the database refused. */
    static String rootMessage(Throwable failure) {
        Throwable root = failure;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root instanceof SQLException sql ? sql.getSQLState() + " " + sql.getMessage().strip()
            : String.valueOf(root.getMessage());
    }

    /**
     * The runtime role of the service: the role its sessions run under after a
     * call. Where the profile names one, a derived role that differs is a
     * finding at {@code runtime role}.
     */
    static String runtimeRole(ServiceUnderTest service, Findings findings) {
        ServiceDatabase database = service.database();
        String runtime = database.runtimeRole(() ->
            service.rest(service.writer(), Role.LIST, Bindings.in(service.fixture().scopes().visible())).send());
        database.settings().runtimeRole().filter(expected -> !expected.equals(runtime)).ifPresent(expected ->
            findings.add("runtime role " + runtime, "the service's sessions run under " + runtime + ", and the profile "
                + "names " + expected + " under settings.Database.runtimeRole"));
        return runtime;
    }

    /**
     * The migrator of the service: the one role the migration history names as
     * its installer. Several, or none, is a finding at {@code migrator}; the
     * answer is then empty.
     */
    static Optional<String> migrator(ServiceUnderTest service, Findings findings) {
        ServiceDatabase database = service.database();
        Set<String> installers = database.asSuperuser(database::installers);
        if (installers.size() != 1) {
            findings.add("migrator", "the migration history names " + installers + " as its installers; one role "
                + "migrates the schema and owns what it creates (ADR-0005 C2)");
            return Optional.empty();
        }
        String migrator = installers.iterator().next();
        database.settings().migratorRole().filter(expected -> !expected.equals(migrator)).ifPresent(expected ->
            findings.add("migrator " + migrator, "the migration history names " + migrator + " as its installer, and "
                + "the profile names " + expected + " under settings.Database.migratorRole"));
        return Optional.of(migrator);
    }
}
