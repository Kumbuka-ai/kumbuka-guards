/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.permissions;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.permissions.PermissionConformanceProbe;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link PermissionConformanceProbe}: red against a gate wrong in every way its half exists for and a role source wrong in every way its half exists for, green against a gate and a role source that keep the catalogue, green in the gate half once its offences are declared, and the role half reported as not run where the profile names no role source.
 */
class PermissionConformanceRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/permissions/";

    @Test
    void the_probe_is_red_against_the_planted_defect() {
        ProbeOutcome outcome = ProbeRunner.run(PermissionConformanceProbe.class, PROFILES + "bad.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.testsRun()).isEqualTo(2);
        assertThat(outcome.messages()).hasSize(2);
        assertThat(outcome.messages()).anySatisfy(message -> assertThat(message)
            .contains("PermissionConformanceProbe (kit/permission-conformance) against fixture: every public method of a gate checks the one permission of its row")
            .contains("  - NoteService.update: checks [fixture.note.read]; its row names fixture.note.update")
            .contains("  - NoteService.withdraw scope: checks its permission as ScopelessPermission over [<<autodetected>>], not as ScopePermission over the scope parameter scope")
            .contains("  - NoteService.both: checks [fixture.note.read, fixture.note.update]; a call checks exactly one permission")
            .contains("  - NoteService.foreign: checks memory.entry.read, which is no permission of fixture")
            .contains("  - NoteService.freshVerb: is a public method of a gate without @PermissionsAllowed")
            .contains("  - NoteService.digest: has a row in the catalogue and no public method of a gate")
            .doesNotContain("  - NoteService.read")
            .doesNotContain("NoteService.withdraw:")
            .doesNotContain("notAVerb"));
        assertThat(outcome.messages()).anySatisfy(message -> assertThat(message)
            .contains("the role source platform.SystemRoles maps the roles of the catalogue to the permissions of their rows, and nothing else")
            .contains("  - owner: grants [fixture.note.read]; the catalogue's row is [fixture.note.read, fixture.note.update]")
            .contains("  - fixture-reader: grants [fixture.note.read, fixture.note.update]; the catalogue's row is [fixture.note.read]")
            .contains("  - administration: grants [fixture.note.read]; the catalogue grants it no permission of fixture")
            .contains("  - administration: is mapped and is no row of the catalogue")
            .contains("  - stray: is mapped and is no row of the catalogue")
            .contains("admits no declared departure")
            .doesNotContain("  - member"));
    }

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(PermissionConformanceProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(2);
    }

    @Test
    void the_gate_half_is_green_once_its_offences_are_declared_and_the_role_half_without_a_role_source_says_it_did_not_run() {
        ProbeOutcome outcome = ProbeRunner.run(PermissionConformanceProbe.class, PROFILES + "bad-declared.yaml");

        assertThat(outcome.testsRun()).isEqualTo(2);
        assertThat(outcome.verdict()).as("a half that does not run is never reported as passed")
            .isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.failures()).singleElement().satisfies(failure -> {
            assertThat(failure.test()).startsWith("the_role_source_grants_each_role_the_permissions_of_its_row");
            assertThat(failure.message()).startsWith("aborted: ")
                .contains("not run against fixture: the profile names no role source (settings.PermissionConformanceProbe.roleSource)");
        });
    }
}
