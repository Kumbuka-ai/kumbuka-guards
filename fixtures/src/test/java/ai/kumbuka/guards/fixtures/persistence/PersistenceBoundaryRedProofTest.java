/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.persistence;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.layers.PersistenceBoundaryProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link PersistenceBoundaryProbe}: red against the entity manager in the domain, a mapping type in tenancy and Panache in a repository, green against the layer model with the tenancy binding the contract admits, and green against the planted defects once they are declared.
 */
class PersistenceBoundaryRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/persistence/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(PersistenceBoundaryProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("PersistenceBoundaryProbe (C17.1) against fixture: the JPA access API lives in repository")
            .contains("  - ai.kumbuka.guards.fixtures.persistence.bad.domain.NoteService: uses the access API jakarta.persistence.EntityManager outside repository")
            .contains("  - ai.kumbuka.guards.fixtures.persistence.bad.tenancy.StringUuidConverter: uses the mapping type jakarta.persistence.AttributeConverter outside domain")
            .contains("  - ai.kumbuka.guards.fixtures.persistence.bad.tenancy.StringUuidConverter: uses the mapping type jakarta.persistence.Converter outside domain")
            .contains("  - ai.kumbuka.guards.fixtures.persistence.bad.repository.NoteRepository: uses Panache, io.quarkus.hibernate.orm.panache.PanacheRepository")
            .doesNotContain("TenantDatabaseBinding")
            .doesNotContain("ai.kumbuka.guards.fixtures.persistence.bad.domain.Note:");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(PersistenceBoundaryProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(PersistenceBoundaryProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
    }
}
