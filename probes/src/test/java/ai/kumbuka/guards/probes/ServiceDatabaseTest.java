/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The database access of the probes, as far as it is decidable without a
 * database: the forms it names relations and roles in, and that every helper it
 * lays down quotes an identifier only inside the database, through
 * {@code format('%I')}, never by splicing it into the text of a statement.
 */
class ServiceDatabaseTest {

    @Test
    void a_relation_is_named_by_schema_and_name() {
        ServiceDatabase.Relation relation = new ServiceDatabase.Relation("notes", "note");

        assertThat(relation.qualified()).isEqualTo("notes.note");
        assertThat(List.of(new ServiceDatabase.Relation("notes", "z"), relation).stream().sorted().toList())
            .containsExactly(relation, new ServiceDatabase.Relation("notes", "z"));
    }

    @Test
    void a_superuser_and_a_role_with_bypassrls_are_exempt_and_no_other() {
        assertThat(new ServiceDatabase.RoleAttributes("r", true, false, false, false).exemptFromRowLevelSecurity())
            .isTrue();
        assertThat(new ServiceDatabase.RoleAttributes("r", false, true, false, false).exemptFromRowLevelSecurity())
            .isTrue();
        assertThat(new ServiceDatabase.RoleAttributes("r", false, false, true, true).exemptFromRowLevelSecurity())
            .isFalse();
    }

    @Test
    void the_privileges_are_those_of_a_table_grant() {
        assertThat(ServiceDatabase.PRIVILEGES)
            .containsExactly("SELECT", "INSERT", "UPDATE", "DELETE", "TRUNCATE", "REFERENCES", "TRIGGER");
    }

    @Test
    void every_dynamic_statement_of_the_helpers_quotes_its_identifiers_in_the_database() {
        Pattern execute = Pattern.compile("EXECUTE format\\(('[^']*'|\\$create\\$.*?\\$create\\$)");
        int dynamic = 0;
        for (String helper : ServiceDatabase.helpers()) {
            assertThat(helper).as("a helper is a constant without a placeholder of JDBC").doesNotContain("?");
            Matcher m = execute.matcher(helper);
            while (m.find()) {
                dynamic++;
                String template = m.group(1);
                assertThat(template).as("the template of %s", helper).doesNotContain("%s");
            }
        }
        assertThat(dynamic).as("the helpers that run a statement they build").isGreaterThanOrEqualTo(5);
        assertThat(ServiceDatabase.helpers()).allSatisfy(helper -> assertThat(helper)
            .doesNotContainIgnoringCase("drop "));
    }

    @Test
    void the_copy_names_every_column_but_the_generated_ones_each_quoted_in_the_database() {
        String writeCopy = ServiceDatabase.helpers().stream()
            .filter(helper -> helper.contains("FUNCTION kumbuka_probe.write_copy(")).findFirst().orElseThrow();

        assertThat(writeCopy).as("the column list, built from the catalogue")
            .contains("string_agg(format('%I', a.attname)")
            .contains("a.attnum > 0").contains("NOT a.attisdropped").contains("a.attgenerated = ''");
        assertThat(writeCopy).as("the insert names its columns and keeps the identity values")
            .contains("'INSERT INTO %I.%I ('").contains(") OVERRIDING SYSTEM VALUE SELECT ")
            .doesNotContain(")).*");
    }
}
