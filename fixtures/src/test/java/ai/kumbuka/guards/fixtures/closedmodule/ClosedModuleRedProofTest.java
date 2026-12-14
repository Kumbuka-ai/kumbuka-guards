/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.closedmodule;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.texts.MessageBundleProbe;
import ai.kumbuka.guards.statics.texts.MessagePlaceholderTypeProbe;
import ai.kumbuka.guards.statics.texts.PositivePhrasingLintProbe;
import ai.kumbuka.guards.statics.time.ClockUsageProbe;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of the four probes against the closed module of an edition,
 * which formulates no text for a caller and owns no table: a rule without its
 * subject there binds nothing, and every rule with one binds as it binds a
 * service. Each case has its counterpart, the same code under the profile
 * {@code service} or a closed module that does carry the subject.
 */
class ClosedModuleRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/closedmodule/";

    @Nested
    class MessageBundle {

        @Test
        void a_closed_module_without_a_bundle_and_without_a_sentence_in_java_is_green() {
            ProbeOutcome outcome = ProbeRunner.run(MessageBundleProbe.class, PROFILES + "plain.yaml");

            assertThat(outcome.messages()).isEmpty();
            assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
            assertThat(outcome.testsRun()).isEqualTo(1);
        }

        @Test
        void a_closed_module_without_a_bundle_is_red_against_a_sentence_in_java() {
            ProbeOutcome outcome = ProbeRunner.run(MessageBundleProbe.class, PROFILES + "prose.yaml");

            assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
            assertThat(outcome.messages()).singleElement().asString()
                .contains("MessageBundleProbe (C12.1, C12.2, C12.4) against fixture: every text addressed to a caller "
                    + "lives in a message bundle")
                .contains("  - ai.kumbuka.guards.fixtures.closedmodule.prose.adapter.rest.UnauthorizedMapper: line ")
                .contains(" holds the sentence \"the token has expired, sign in again\"")
                .doesNotContain("no @MessageBundle");
        }

        @Test
        void a_service_without_a_bundle_stays_red_for_the_missing_bundle() {
            ProbeOutcome outcome = ProbeRunner.run(MessageBundleProbe.class, PROFILES + "plain-service.yaml");

            assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
            assertThat(outcome.messages()).singleElement().asString()
                .isEqualTo("MessageBundleProbe against fixture: no @MessageBundle under "
                    + "ai.kumbuka.guards.fixtures.closedmodule.plain; every service addresses texts to callers and "
                    + "keeps them in bundles (C12.1)");
        }
    }

    @Nested
    class TextsOfABundle {

        @Test
        void the_placeholder_probe_is_aborted_against_a_closed_module_without_a_bundle() {
            ProbeOutcome outcome = ProbeRunner.run(MessagePlaceholderTypeProbe.class, PROFILES + "plain.yaml");

            assertThat(outcome.verdict()).as("a probe that does not run is never reported as passed")
                .isEqualTo(ProbeOutcome.Verdict.FAILED);
            assertThat(outcome.messages()).singleElement().asString()
                .startsWith("aborted: ")
                .contains("MessagePlaceholderTypeProbe not run against fixture: the closed module carries no "
                    + "@MessageBundle under ai.kumbuka.guards.fixtures.closedmodule.plain");
        }

        @Test
        void the_phrasing_lint_is_aborted_against_a_closed_module_without_a_bundle_and_asks_no_floor() {
            ProbeOutcome outcome = ProbeRunner.run(PositivePhrasingLintProbe.class, PROFILES + "plain.yaml");

            assertThat(outcome.verdict()).as("a probe that does not run is never reported as passed")
                .isEqualTo(ProbeOutcome.Verdict.FAILED);
            assertThat(outcome.messages()).singleElement().asString()
                .startsWith("aborted: ")
                .contains("PositivePhrasingLintProbe not run against fixture: the closed module carries no "
                    + "@MessageBundle under ai.kumbuka.guards.fixtures.closedmodule.plain")
                .doesNotContain("floor is required");
        }

        @Test
        void the_placeholder_probe_runs_in_full_against_a_closed_module_with_a_bundle() {
            ProbeOutcome sound = ProbeRunner.run(MessagePlaceholderTypeProbe.class, PROFILES + "placeholders.yaml");
            ProbeOutcome bare = ProbeRunner.run(MessagePlaceholderTypeProbe.class, PROFILES + "bundled.yaml");

            assertThat(sound.messages()).isEmpty();
            assertThat(sound.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
            assertThat(bare.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
            assertThat(bare.messages()).singleElement().asString()
                .doesNotStartWith("aborted")
                .isEqualTo("MessagePlaceholderTypeProbe against fixture: the bundles take no placeholder, so there is "
                    + "nothing to judge");
        }

        @Test
        void the_phrasing_lint_runs_in_full_against_a_closed_module_with_a_bundle_and_asks_its_floor() {
            ProbeOutcome unset = ProbeRunner.run(PositivePhrasingLintProbe.class, PROFILES + "bundled.yaml");
            ProbeOutcome set = ProbeRunner.run(PositivePhrasingLintProbe.class, PROFILES + "bundled-floor.yaml");

            assertThat(unset.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
            assertThat(unset.messages()).singleElement().asString()
                .doesNotStartWith("aborted")
                .contains("settings.PositivePhrasingLintProbe.floor is required");
            assertThat(set.messages()).isEmpty();
            assertThat(set.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        }
    }

    @Nested
    class Clock {

        @Test
        void a_closed_module_without_a_migration_line_needs_no_token_columns() {
            ProbeOutcome outcome = ProbeRunner.run(ClockUsageProbe.class, PROFILES + "plain.yaml");

            assertThat(outcome.messages()).isEmpty();
            assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
            assertThat(outcome.testsRun()).isEqualTo(1);
        }

        @Test
        void a_closed_module_without_a_migration_line_is_red_against_a_read_past_the_clock() {
            ProbeOutcome outcome = ProbeRunner.run(ClockUsageProbe.class, PROFILES + "clockless.yaml");

            assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
            assertThat(outcome.messages()).singleElement().asString()
                .startsWith("ClockUsageProbe (C20.1) against fixture: the current time is read from one injected "
                    + "java.time.Clock")
                .contains("  - ai.kumbuka.guards.fixtures.closedmodule.clockless.domain.Expiry: reads the time past "
                    + "the clock: Instant.now() (line ")
                .doesNotContain("tokenColumns");
        }

        @Test
        void a_closed_module_with_a_migration_line_needs_its_token_columns() {
            ProbeOutcome outcome = ProbeRunner.run(ClockUsageProbe.class, PROFILES + "lined.yaml");

            assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
            assertThat(outcome.messages()).singleElement().asString()
                .isEqualTo("settings.ClockUsageProbe.tokenColumns is required: the probe reads which columns the "
                    + "service hands out as a conflict token, as table.column, and judges what the migrations leave "
                    + "on them. Set it in kumbuka-guards.yaml");
        }

        @Test
        void a_service_needs_its_token_columns_with_and_without_a_migration_line() {
            for (String profile : new String[] {"lined-service.yaml", "plain-service.yaml"}) {
                ProbeOutcome outcome = ProbeRunner.run(ClockUsageProbe.class, PROFILES + profile);

                assertThat(outcome.verdict()).as(profile).isEqualTo(ProbeOutcome.Verdict.FAILED);
                assertThat(outcome.messages()).as(profile).singleElement().asString()
                    .isEqualTo("settings.ClockUsageProbe.tokenColumns is required: the probe reads which columns the "
                        + "service hands out as a conflict token, as table.column, and judges what the migrations "
                        + "leave on them. Set it in kumbuka-guards.yaml");
            }
        }
    }
}
