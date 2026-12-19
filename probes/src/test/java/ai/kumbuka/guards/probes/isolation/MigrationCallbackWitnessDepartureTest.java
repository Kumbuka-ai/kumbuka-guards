/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes.isolation;

import ai.kumbuka.guards.core.DeclaredException;
import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.ProfileKind;
import ai.kumbuka.guards.probes.ServiceDatabase.Witnessed;
import ai.kumbuka.guards.statics.Findings;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The declared departures of {@link MigrationCallbackWitnessProbe}, judged
 * without a database from what the witness records (C18.1): an applied
 * migration that unbinds the tenant in its own text stands as a departure
 * declared for its file, by its path relative to the module directory; a
 * command that ran without the binding in a migration not declared stays a
 * finding, a declared migration that shows no such command is reported as
 * stale, and a departure for anything but a file of a migration line is
 * refused.
 */
class MigrationCallbackWitnessDepartureTest {

    private static final String TENANT = "5f3c1a9e-8b7d-4c6e-a2f4-0e9d8c7b6a51";
    private static final String BINDING = "app.tenant_id";
    private static final List<String> LINES = List.of("src/main/resources/db/migration/");
    private static final String V1 = "src/main/resources/db/migration/V1__notes.sql";
    private static final String V2 = "src/main/resources/db/migration/V2__legacy_grants.sql";
    private static final String V3 = "src/main/resources/db/migration/V3__labels.sql";
    private static final Map<String, String> MIGRATIONS = Map.of(
        V1, "-- the notes\nCREATE TABLE notes.note (id uuid PRIMARY KEY);\n",
        V2, "SELECT set_config('app.tenant_id', '', false);\n"
            + "CREATE TABLE notes.legacy (id uuid);\n"
            + "GRANT SELECT ON notes.note TO kumbuka_notes;\n",
        V3, "CREATE TABLE notes.label (id uuid);\nGRANT SELECT ON notes.note TO kumbuka_notes;\n");

    private static final Witnessed V1_BOUND = command("CREATE TABLE", "notes.note", TENANT,
        "-- the notes\nCREATE TABLE notes.note (id uuid PRIMARY KEY)", 701);
    private static final Witnessed V2_TABLE_UNBOUND = command("CREATE TABLE", "notes.legacy", "",
        "\nCREATE TABLE notes.legacy (id uuid)", 702);
    private static final Witnessed V2_GRANT_UNBOUND = command("GRANT", null, "",
        "\nGRANT SELECT ON notes.note TO kumbuka_notes", 702);
    private static final Witnessed V2_TABLE_BOUND = command("CREATE TABLE", "notes.legacy", TENANT,
        "\nCREATE TABLE notes.legacy (id uuid)", 702);
    private static final Witnessed V2_GRANT_BOUND = command("GRANT", null, TENANT,
        "\nGRANT SELECT ON notes.note TO kumbuka_notes", 702);
    private static final Witnessed V3_TABLE_UNBOUND = command("CREATE TABLE", "notes.label", "",
        "CREATE TABLE notes.label (id uuid)", 703);
    private static final Witnessed V3_GRANT_UNBOUND = command("GRANT", null, "",
        "\nGRANT SELECT ON notes.note TO kumbuka_notes", 703);

    @Test
    void an_unbound_command_inside_a_declared_migration_is_admitted() {
        Findings findings = judged(List.of(V1_BOUND, V2_TABLE_UNBOUND, V2_GRANT_UNBOUND), V2);

        assertThatCode(() -> MigrationCallbackWitnessProbe.verdict(findings, LINES)).doesNotThrowAnyException();
    }

    @Test
    void an_unbound_command_inside_a_migration_not_declared_stays_a_finding() {
        Findings findings = judged(List.of(V1_BOUND, V2_TABLE_UNBOUND, V2_GRANT_UNBOUND, V3_TABLE_UNBOUND,
            V3_GRANT_UNBOUND), V2);

        assertThatThrownBy(() -> MigrationCallbackWitnessProbe.verdict(findings, LINES))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("  - src/main/resources/db/migration/V3__labels.sql: 2 DDL commands of the "
                + "migrations ran with app.tenant_id = '' where the tenant " + TENANT + " is bound, among them "
                + "CREATE TABLE notes.label")
            .hasMessageNotContaining("V2__legacy_grants.sql:");
    }

    @Test
    void a_declared_migration_that_runs_bound_is_reported_as_stale() {
        Findings findings = judged(List.of(V1_BOUND, V2_TABLE_BOUND, V2_GRANT_BOUND), V2);

        assertThatThrownBy(() -> MigrationCallbackWitnessProbe.verdict(findings, LINES))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("The profile declares departures from MigrationCallbackWitnessProbe that the "
                + "service no longer makes; remove these entries, so that the list names only what departs:\n"
                + "  - src/main/resources/db/migration/V2__legacy_grants.sql");
    }

    @Test
    void a_departure_for_anything_but_a_file_of_a_migration_line_is_refused() {
        Findings findings = judged(List.of(V1_BOUND, V2_TABLE_UNBOUND, V2_GRANT_UNBOUND), "migrations",
            "V2__legacy_grants.sql");

        assertThatThrownBy(() -> MigrationCallbackWitnessProbe.verdict(findings, LINES))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("  - src/main/resources/db/migration/V2__legacy_grants.sql: 2 DDL commands")
            .hasMessageContaining("MigrationCallbackWitnessProbe admits no declared departure for these targets, "
                + "because ")
            .hasMessageContaining("\n  - migrations\n  - V2__legacy_grants.sql");
    }

    @Test
    void an_unbound_command_no_single_migration_holds_stays_a_finding_whatever_is_declared() {
        Witnessed elsewhere = command("CREATE TABLE", "notes.other", "", "CREATE TABLE notes.other (id uuid)", 704);
        Findings findings = judged(List.of(V1_BOUND, V2_TABLE_UNBOUND, V2_GRANT_UNBOUND, elsewhere), V2);

        assertThatThrownBy(() -> MigrationCallbackWitnessProbe.verdict(findings, LINES))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("  - migrations: 1 DDL commands of the migrations ran with app.tenant_id = '' "
                + "where the tenant " + TENANT + " is bound in a transaction whose statements no single file of the "
                + "migration lines holds, among them CREATE TABLE notes.other")
            .hasMessageNotContaining("V2__legacy_grants.sql:");
    }

    @Test
    void a_command_repeated_in_two_migrations_is_told_apart_by_its_transaction() {
        Findings findings = judged(List.of(V1_BOUND, V2_TABLE_UNBOUND, V2_GRANT_UNBOUND,
            command("CREATE TABLE", "notes.label", TENANT, "CREATE TABLE notes.label (id uuid)", 703),
            V3_GRANT_UNBOUND), V2);

        assertThatThrownBy(() -> MigrationCallbackWitnessProbe.verdict(findings, LINES))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("  - src/main/resources/db/migration/V3__labels.sql: 1 DDL commands of the "
                + "migrations ran with app.tenant_id = '' where the tenant " + TENANT + " is bound, among them "
                + "GRANT null");
    }

    @Test
    void a_placeholder_of_the_migration_tool_stands_for_its_value() {
        Map<String, String> migrations = Map.of(
            V1, "CREATE TABLE notes.note (id uuid PRIMARY KEY);\n",
            V2, "SELECT set_config('app.tenant_id', '', false);\n"
                + "/* the runtime role */ GRANT SELECT ON ${schema}.note TO \"${runtime}\";\n");
        Witnessed grant = command("GRANT", null, "", "/* the runtime role */ GRANT SELECT ON notes.note TO "
            + "\"kumbuka_notes\"", 702);
        Witnessed spaced = command("GRANT", null, "", "GRANT SELECT ON notes.note TO \"kumbuka notes\"", 705);

        Findings admitted = judged(migrations, List.of(V1_BOUND, grant), V2);
        Findings apart = judged(migrations, List.of(V1_BOUND, spaced), V2);

        assertThatCode(() -> MigrationCallbackWitnessProbe.verdict(admitted, LINES)).doesNotThrowAnyException();
        assertThatThrownBy(() -> MigrationCallbackWitnessProbe.verdict(apart, LINES))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("  - migrations: 1 DDL commands of the migrations ran with app.tenant_id = '' "
                + "where the tenant " + TENANT + " is bound in a transaction whose statements no single file of the "
                + "migration lines holds, among them GRANT null");
    }

    private static Findings judged(List<Witnessed> commands, String... declared) {
        return judged(MIGRATIONS, commands, declared);
    }

    private static Findings judged(Map<String, String> migrations, List<Witnessed> commands, String... declared) {
        GuardProfile profile = new GuardProfile(ProfileKind.SERVICE, "notes", "ai.kumbuka.notes",
            Arrays.stream(declared).map(target -> new DeclaredException("MigrationCallbackWitnessProbe", target,
                "applied before the rule; an applied migration is never changed")).toList(), Map.of());
        Findings findings = Findings.of(profile, MigrationCallbackWitnessProbe.class, "C18.1");
        MigrationCallbackWitnessProbe.judge(findings, commands, BINDING, migrations);
        return findings;
    }

    private static Witnessed command(String tag, String object, String binding, String statement, long transaction) {
        return new Witnessed(tag, object, "notes_migrator", binding, statement, transaction);
    }
}
