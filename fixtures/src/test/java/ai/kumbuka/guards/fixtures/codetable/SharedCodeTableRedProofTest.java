/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.codetable;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.refusals.SharedCodeTableProbe;
import ai.kumbuka.guards.templates.CanonicalCodeTable;
import ai.kumbuka.guards.templates.CanonicalSources;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link SharedCodeTableProbe}: red against a shared code
 * missing, a shared code with another status, a member of data outside the
 * list, a conditional row neither carried nor declared, a departure declared
 * for a row every service carries, a departure the service no longer makes,
 * and the canonical table changed against its checksum; aborted where the
 * profile is no service; green against the sound case with its conditional
 * rows declared and a code of its own.
 */
class SharedCodeTableRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/codetable/";

    @Test
    void the_probe_is_green_against_the_sound_case() {
        ProbeOutcome outcome = ProbeRunner.run(SharedCodeTableProbe.class, PROFILES + "good.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_red_against_a_missing_shared_code() {
        ProbeOutcome outcome = ProbeRunner.run(SharedCodeTableProbe.class, PROFILES + "missing.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("SharedCodeTableProbe (C8.7) against fixture: every code of the shared table is carried with "
                + "the table's status, and data carries no member outside the shared list")
            .contains("  - HEADER_INVALID not carried: is a code of the shared table, and the contract gives every "
                + "service its condition (Kumbuka-Surface with another value or more than once (C14.5))")
            .doesNotContain("NOTE_ARCHIVED")
            .doesNotContain("CLAIM_HELD");
    }

    @Test
    void the_probe_is_red_against_a_status_other_than_the_tables() {
        ProbeOutcome outcome = ProbeRunner.run(SharedCodeTableProbe.class, PROFILES + "status.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("  - CONFLICT_TOKEN_STALE status: answers 409; the shared table says 412")
            .doesNotContain("not carried:");
    }

    @Test
    void the_probe_is_red_against_a_member_outside_the_list() {
        ProbeOutcome outcome = ProbeRunner.run(SharedCodeTableProbe.class, PROFILES + "member.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("  - data.holder: is carried by adapter.payload.RefusalDataPayload and is no member of the "
                + "shared list")
            .doesNotContain("data.attempted").doesNotContain("data.SCHEME").doesNotContain("data.empty");
    }

    @Test
    void the_probe_is_red_against_a_conditional_row_neither_carried_nor_declared() {
        ProbeOutcome outcome = ProbeRunner.run(SharedCodeTableProbe.class, PROFILES + "good-undeclared.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("  - CLAIM_HELD not carried: is a code of the shared table and not carried; where the service "
                + "has no occasion for its condition (object held by someone else), declare that with the reason")
            .contains("  - ACTOR_DELEGATED not carried:")
            .contains("declare the departure in kumbuka-guards.yaml under exceptions with guard SharedCodeTableProbe");
    }

    @Test
    void the_probe_admits_no_departure_for_a_code_every_service_carries() {
        ProbeOutcome outcome = ProbeRunner.run(SharedCodeTableProbe.class, PROFILES + "good-declared-every.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("SharedCodeTableProbe admits no declared departure for these targets, because C8.7 fixes the "
                + "status of every row, the list of members and the condition of these rows for every service")
            .contains("\n  - HEADER_INVALID not carried");
    }

    @Test
    void the_probe_reports_a_departure_the_service_no_longer_makes() {
        ProbeOutcome outcome = ProbeRunner.run(SharedCodeTableProbe.class, PROFILES + "good-declared-carried.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("The profile declares departures from SharedCodeTableProbe that the service no longer makes")
            .contains("\n  - TRANSITION_REFUSED not carried");
    }

    @Test
    void the_probe_does_not_run_where_the_profile_is_no_service() {
        ProbeOutcome outcome = ProbeRunner.run(SharedCodeTableProbe.class, PROFILES + "router.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .startsWith("skipped: ")
            .contains("SharedCodeTableProbe is not bound by the profile router")
            .contains("ai/kumbuka/guards/core/profiles/router.tsv does not list it");
    }

    /**
     * The canonical table, changed by one status and put ahead of the kit's
     * on a class path of its own: the probe reads it through the checksum
     * list, which does not vouch for it, and is red.
     */
    @Test
    void the_probe_is_red_against_a_changed_canonical_table(@TempDir Path shadow) throws Exception {
        String table = CanonicalSources.data(CanonicalCodeTable.CODES);
        assertThat(table).contains("CONFLICT_TOKEN_STALE\t412\t");
        Path changed = shadow.resolve(CanonicalSources.ROOT + CanonicalCodeTable.CODES);
        Files.createDirectories(changed.getParent());
        Files.writeString(changed, table.replace("CONFLICT_TOKEN_STALE\t412\t", "CONFLICT_TOKEN_STALE\t409\t"),
            StandardCharsets.UTF_8);

        List<String> outcome = runShadowed(shadow);

        assertThat(outcome.get(0)).isEqualTo("FAILED");
        assertThat(outcome.subList(1, outcome.size())).isNotEmpty().allSatisfy(message -> assertThat(message)
            .contains("the canonical table refusal/shared-codes.tsv differs from its checksum in SHA256SUMS"));
    }

    /** The control of the case above: the same class path, with the table as the kit holds it, is green. */
    @Test
    void the_probe_is_green_on_a_class_path_of_its_own_with_the_table_unchanged(@TempDir Path shadow)
            throws Exception {
        Path same = shadow.resolve(CanonicalSources.ROOT + CanonicalCodeTable.CODES);
        Files.createDirectories(same.getParent());
        Files.writeString(same, CanonicalSources.data(CanonicalCodeTable.CODES), StandardCharsets.UTF_8);

        assertThat(runShadowed(shadow)).containsExactly("PASSED");
    }

    /** Runs the probe against the sound case on a class path that puts {@code shadow} first: verdict, then messages. */
    private static List<String> runShadowed(Path shadow) throws Exception {
        List<URL> path = new ArrayList<>();
        path.add(shadow.toUri().toURL());
        String classPath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        for (String entry : classPath.split(File.pathSeparator)) {
            path.add(Path.of(entry).toUri().toURL());
        }
        ClassLoader previous = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader loader = new URLClassLoader(path.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Thread.currentThread().setContextClassLoader(loader);
            Class<?> runner = loader.loadClass(ProbeRunner.class.getName());
            Class<?> probe = loader.loadClass(SharedCodeTableProbe.class.getName());
            Object outcome = runner.getMethod("run", Class.class, String.class).invoke(null, probe,
                PROFILES + "good.yaml");
            Method verdict = outcome.getClass().getMethod("verdict");
            Method messages = outcome.getClass().getMethod("messages");
            List<String> result = new ArrayList<>();
            result.add(String.valueOf(verdict.invoke(outcome)));
            ((List<?>) messages.invoke(outcome)).forEach(message -> result.add(String.valueOf(message)));
            return result;
        } finally {
            Thread.currentThread().setContextClassLoader(previous);
        }
    }
}
