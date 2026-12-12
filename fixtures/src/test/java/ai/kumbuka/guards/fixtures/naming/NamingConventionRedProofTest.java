/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.naming;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.layers.NamingConventionProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link NamingConventionProbe}: red against a service in an adapter package, a resource in the domain, a store, and an entity outside the domain with a suffix; green against the sound case; green against the planted defects once they are declared.
 */
class NamingConventionRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/naming/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(NamingConventionProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("NamingConventionProbe (C2.3) against fixture: a regulated suffix sits in the package it names")
            .contains("  - ai.kumbuka.guards.fixtures.naming.bad.adapter.rest.NoteService: carries the suffix ...Service in adapter.rest; ...Service belongs in domain")
            .contains("  - ai.kumbuka.guards.fixtures.naming.bad.domain.NoteResource: carries the suffix ...Resource in domain; ...Resource belongs in adapter.rest")
            .contains("  - ai.kumbuka.guards.fixtures.naming.bad.domain.NoteStore: carries the suffix ...Store, which no class carries")
            .contains("  - ai.kumbuka.guards.fixtures.naming.bad.repository.NoteRepository$NoteView: carries the suffix ...View in repository; ...View belongs in domain")
            .contains("  - ai.kumbuka.guards.fixtures.naming.bad.repository.NoteRepository$NoteView: is an entity in repository; entities live in domain")
            .contains("  - ai.kumbuka.guards.fixtures.naming.bad.repository.NoteRepository$NoteView: is an entity named with the suffix ...View; an entity is the bare noun")
            .doesNotContain("ai.kumbuka.guards.fixtures.naming.bad.repository.NoteRepository:");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(NamingConventionProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_green_against_the_planted_defect_once_it_is_declared_with_a_reason() {
        ProbeOutcome outcome = ProbeRunner.run(NamingConventionProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
    }
}
