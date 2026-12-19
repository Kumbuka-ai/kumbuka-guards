/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.edition;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.edition.EnterpriseCatalogueAbsenceProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of the departure {@link EnterpriseCatalogueAbsenceProbe} admits
 * for a migration: a migration that widens a type check of the store to the
 * enterprise types passes where the profile declares it with its reason, and is
 * red where it does not; a departure for a Java source is refused, and so is
 * one that names a migration by its bare file name under a line that is not the
 * module directory, since that name lies under no line; a departure for a
 * migration that names neither type is reported as stale. A migration line that
 * is the module directory itself ({@code module:.}) admits the same departure,
 * named by the path relative to the module directory, and still none for a Java
 * source; under it the bare file name of a migration directly in the module
 * directory is that path and passes, while the bare file name of a migration in
 * a directory meets no finding, which stays open, and is reported as stale.
 */
class EnterpriseCatalogueMigrationDepartureRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/edition/";
    private static final String WIDENING = "src/test/resources/trees/edition/migration/db/migration/V2__widen_field_type.sql";
    private static final String MODULE_LINE_WIDENING = "db/V2__widen_field_type.sql";

    @Test
    void a_declared_migration_that_widens_a_type_check_passes() {
        ProbeOutcome outcome = ProbeRunner.run(EnterpriseCatalogueAbsenceProbe.class, PROFILES + "migration-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_same_migration_without_a_declaration_is_red() {
        ProbeOutcome outcome = ProbeRunner.run(EnterpriseCatalogueAbsenceProbe.class, PROFILES + "migration.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("  - " + WIDENING + ": names the type record")
            .contains("  - " + WIDENING + ": names the type versioned_ref")
            .contains("declare the departure in kumbuka-guards.yaml")
            .doesNotContain("V1__create_field.sql");
    }

    @Test
    void a_departure_for_a_java_source_or_a_bare_file_name_is_refused() {
        ProbeOutcome outcome = ProbeRunner.run(EnterpriseCatalogueAbsenceProbe.class, PROFILES + "source-declared.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        String message = outcome.messages().getFirst();
        assertThat(message)
            .contains("  - TypeCheck.java: names the type record")
            .contains("EnterpriseCatalogueAbsenceProbe admits no declared departure for these targets")
            .contains("  - TypeCheck.java\n")
            .contains("  - V2__widen_field_type.sql");
        assertThat(message.substring(message.indexOf("admits no declared departure")))
            .doesNotContain(WIDENING);
    }

    @Test
    void a_departure_for_a_migration_without_a_finding_is_stale() {
        ProbeOutcome outcome = ProbeRunner.run(EnterpriseCatalogueAbsenceProbe.class, PROFILES + "stale-declared.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("that the service no longer makes")
            .contains("  - src/test/resources/trees/edition/good/db/migration/V1__create_field.sql")
            .doesNotContain("admits no declared departure");
    }

    @Test
    void a_declared_migration_under_a_line_that_is_the_module_directory_passes() {
        ProbeOutcome outcome = ProbeRunner.run(EnterpriseCatalogueAbsenceProbe.class,
            PROFILES + "module-line-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void a_departure_for_a_java_source_under_a_line_that_is_the_module_directory_is_refused() {
        ProbeOutcome outcome = ProbeRunner.run(EnterpriseCatalogueAbsenceProbe.class,
            PROFILES + "module-line-source-declared.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        String message = outcome.messages().getFirst();
        assertThat(message)
            .contains("  - TypeCheck.java: names the type record")
            .contains("EnterpriseCatalogueAbsenceProbe admits no declared departure for these targets");
        assertThat(message.substring(message.indexOf("admits no declared departure")))
            .endsWith("remove these entries from the profile:\n  - TypeCheck.java")
            .doesNotContain(MODULE_LINE_WIDENING);
    }

    @Test
    void a_migration_directly_in_the_module_directory_declared_by_its_bare_file_name_passes_under_that_line() {
        ProbeOutcome outcome = ProbeRunner.run(EnterpriseCatalogueAbsenceProbe.class,
            PROFILES + "module-root-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void a_migration_in_a_directory_declared_by_its_bare_file_name_stays_open_and_the_declaration_is_stale() {
        ProbeOutcome outcome = ProbeRunner.run(EnterpriseCatalogueAbsenceProbe.class,
            PROFILES + "module-line-bare-name-declared.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("  - db/V2__widen_field_type.sql: names the type record")
            .contains("  - db/V2__widen_field_type.sql: names the type versioned_ref")
            .endsWith("that the service no longer makes; remove these entries, so that the list names only what "
                + "departs:\n  - V2__widen_field_type.sql")
            .doesNotContain("admits no declared departure");
    }
}
