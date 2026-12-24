/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.declaration;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.declaration.DeclarationShapeProbe;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link DeclarationShapeProbe}: red against a declaration with one planted defect of each kind, green against the declaration of the contract shape, red against a declared departure, which the probe admits none of, and loud where no declaration was written.
 *
 * <p>The optional members {@code permissions} and {@code value_forms}: green where both are in their shape, red at the path of each defect in them and for an empty list, and the top level still closed to any other member. The sound case carries neither and stays green, so both are optional.
 */
class DeclarationShapeRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/declaration/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(DeclarationShapeProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("DeclarationShapeProbe (C5.3, C5.4, C5.5, C5.8) against fixture: the declaration ")
            .contains("  - $.shape_version: '2' is not '3'")
            .contains("  - $: missing 'rule_carrying'")
            .contains("  - $.technical_address_form: null; a member without a value is left out")
            .contains("  - $.calls[0].arguments[0].placement: 'top' is not one of [TOP, FIELDS]")
            .contains("  - $.calls[0].arguments[1].default: a string where the argument is integer")
            .contains("  - $.calls[0].arguments[2].value_descriptions: describes [decision, open-question] where the values are [decision, open_question]; one description per value, in the same order")
            .contains("  - $.calls[0].arguments[2].values[1]: the selector 'open_question' is not written with hyphens")
            .contains("  - $.reasons[0].message_pattern: not the template of the first message alone")
            .doesNotContain("items[0]")
            .doesNotContain("$.reasons[1]");
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(DeclarationShapeProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_admits_no_declared_departure_and_says_so() {
        ProbeOutcome outcome = ProbeRunner.run(DeclarationShapeProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("DeclarationShapeProbe admits no declared departure");
    }

    @Test
    void the_probe_fails_loud_where_no_declaration_was_written() {
        ProbeOutcome outcome = ProbeRunner.run(DeclarationShapeProbe.class, PROFILES + "absent.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .startsWith("DeclarationShapeProbe against fixture: no declaration at ")
            .contains("trees/declaration/absent/declaration.json");
    }

    @Test
    void the_probe_is_green_against_permissions_and_value_forms_in_their_shape() {
        ProbeOutcome outcome = ProbeRunner.run(DeclarationShapeProbe.class, PROFILES + "forms.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_red_at_the_path_of_each_defect_in_permissions_and_value_forms() {
        ProbeOutcome outcome = ProbeRunner.run(DeclarationShapeProbe.class, PROFILES + "forms-bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(findingsOf(outcome)).containsExactlyInAnyOrder(
            "$.permissions[0]: '' does not match ^[a-z]+(\\.[a-z]+(-[a-z]+)*)+$",
            "$.permissions[1]: 'notes.field.Reveal' does not match ^[a-z]+(\\.[a-z]+(-[a-z]+)*)+$",
            "$.value_forms[0]: missing 'description'",
            "$.value_forms[1]: 'kind' is not a member of this level",
            "$.value_forms[2].form: string where the schema says object");
    }

    @Test
    void the_probe_is_red_against_empty_lists_of_permissions_and_value_forms() {
        ProbeOutcome outcome = ProbeRunner.run(DeclarationShapeProbe.class, PROFILES + "forms-empty.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(findingsOf(outcome)).containsExactlyInAnyOrder(
            "$.permissions: fewer than 1 items",
            "$.value_forms: fewer than 1 items");
    }

    @Test
    void the_probe_is_red_against_another_unknown_member_beside_permissions_and_value_forms() {
        ProbeOutcome outcome = ProbeRunner.run(DeclarationShapeProbe.class, PROFILES + "forms-unknown.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(findingsOf(outcome)).containsExactly(
            "$: 'grants' is not a member of this level");
    }

    /** The findings of the single message of a red outcome, one per line, without the list marker. */
    private static List<String> findingsOf(ProbeOutcome outcome) {
        assertThat(outcome.messages()).singleElement().asString()
            .startsWith("DeclarationShapeProbe (C5.3, C5.4, C5.5, C5.8) against fixture: the declaration ");
        return outcome.messages().get(0).lines()
            .filter(line -> line.startsWith("  - "))
            .map(line -> line.substring(4))
            .toList();
    }
}
