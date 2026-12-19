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
 * The red proof of {@link EnterpriseCatalogueAbsenceProbe}: red against a type check, a store and texts that name the enterprise types, green against a community tree that names none, not run and reported so against an enterprise edition repository, and red against a departure declared for a Java source, which the probe admits none of (the departure for a migration is proved in {@link EnterpriseCatalogueMigrationDepartureRedProofTest}).
 */
class EnterpriseCatalogueAbsenceRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/edition/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(EnterpriseCatalogueAbsenceProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("EnterpriseCatalogueAbsenceProbe (DEC-0060/C11) against fixture: the community code, its migrations and its texts name neither [record, versioned_ref] as a type")
            .contains("  - TypeCheck.java: names the type record")
            .contains("  - TypeCheck.java: names the type versioned_ref")
            .contains("  - src/test/resources/trees/edition/bad/db/migration/V1__create_field.sql: names the type record")
            .contains("  - src/test/resources/trees/edition/bad/db/migration/V1__create_field.sql: names the type versioned_ref")
            .contains("  - argument.properties: names the type record in kindValues")
            .contains("  - tool.properties: names the type record in kinds")
            .contains("  - value.properties: names the type versioned_ref in pinned")
            .doesNotContain("Documented.java")
            .doesNotContain("in history")
            .doesNotContain("in unrelate");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(EnterpriseCatalogueAbsenceProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_does_not_run_where_the_condition_is_not_set_and_says_so() {
        ProbeOutcome outcome = ProbeRunner.run(EnterpriseCatalogueAbsenceProbe.class, PROFILES + "enterprise.yaml");

        assertThat(outcome.verdict()).as("a probe that does not run is never reported as passed")
            .isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .startsWith("skipped: ")
            .contains("EnterpriseCatalogueAbsenceProbe is not bound by the profile edition")
            .contains("ai/kumbuka/guards/core/profiles/edition.tsv does not list it");
    }

    @Test
    void a_departure_declared_for_a_java_source_is_refused_and_said_so() {
        ProbeOutcome outcome = ProbeRunner.run(EnterpriseCatalogueAbsenceProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("EnterpriseCatalogueAbsenceProbe admits no declared departure");
    }
}
