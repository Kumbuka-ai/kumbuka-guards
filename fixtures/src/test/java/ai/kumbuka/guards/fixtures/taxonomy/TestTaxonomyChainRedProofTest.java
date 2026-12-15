/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.taxonomy;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.tests.TestTaxonomyProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link TestTaxonomyProbe} against a database started more than one call away
 * from the test: a stack constructs the container in a step of its own, a test
 * resource starts the stack, and a launcher starts the test resource. Green where
 * the chain ends at the database, for a {@code @QuarkusTest} with the test
 * resource and for an *IT that starts the launcher; red against the same chain
 * that ends at no database.
 */
class TestTaxonomyChainRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/taxonomy/";

    @Test
    void the_probe_is_green_against_a_database_started_through_a_chain_of_starters() {
        ProbeOutcome outcome = ProbeRunner.run(TestTaxonomyProbe.class, PROFILES + "chain.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
    }

    @Test
    void the_probe_is_red_against_a_chain_that_ends_at_no_database() {
        ProbeOutcome outcome = ProbeRunner.run(TestTaxonomyProbe.class, PROFILES + "loose.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("  - ai.kumbuka.guards.fixtures.taxonomy.loose.ComposedIT: boots the service with no test "
                + "resource that starts the database; an *IT runs against the real database (C22.3)")
            .contains("  - ai.kumbuka.guards.fixtures.taxonomy.loose.LaunchedIT: is no @QuarkusTest and starts no "
                + "database; an *IT runs against the real database (C22.3)");
    }
}
