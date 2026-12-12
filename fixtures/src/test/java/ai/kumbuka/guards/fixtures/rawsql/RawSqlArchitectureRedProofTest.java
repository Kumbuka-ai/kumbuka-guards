/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.rawsql;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.tenancy.RawSqlArchitectureProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link RawSqlArchitectureProbe}: red against native SQL in the domain without a binding, a statement more than declared and a connection fetched without a binding, green where every class with native SQL is bound, placed and declared with its count, and green against the planted defects once they are declared.
 */
class RawSqlArchitectureRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/rawsql/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(RawSqlArchitectureProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("RawSqlArchitectureProbe (C17.2) against fixture: raw SQL runs under @TenantBound, native SQL lives in repository and the two tenancy classes")
            .contains("  - ai.kumbuka.guards.fixtures.rawsql.bad.domain.NoteService unbound: issues raw SQL without an applied @TenantBound, on the class or a method")
            .contains("  - ai.kumbuka.guards.fixtures.rawsql.bad.domain.NoteService outside repository: issues native SQL in domain; native SQL lives in repository")
            .contains("  - ai.kumbuka.guards.fixtures.rawsql.bad.domain.NoteService native 1: issues 1 native statement(s)")
            .contains("  - ai.kumbuka.guards.fixtures.rawsql.bad.repository.NoteRepository native 2: issues 2 native statement(s)")
            .contains("  - ai.kumbuka.guards.fixtures.rawsql.bad.repository.ConnectionReader unbound: issues raw SQL without an applied @TenantBound")
            .contains("The profile declares departures from RawSqlArchitectureProbe that the service no longer makes")
            .contains("  - ai.kumbuka.guards.fixtures.rawsql.bad.repository.NoteRepository native 1")
            .doesNotContain("ai.kumbuka.guards.fixtures.rawsql.bad.repository.NoteRepository unbound")
            .doesNotContain("ai.kumbuka.guards.fixtures.rawsql.bad.tenancy.TenantDatabaseBinding unbound")
            .doesNotContain("ai.kumbuka.guards.fixtures.rawsql.bad.tenancy.TenantDatabaseBinding outside")
            .doesNotContain("ai.kumbuka.guards.fixtures.rawsql.bad.repository.ConnectionReader native");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(RawSqlArchitectureProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(RawSqlArchitectureProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }
}
