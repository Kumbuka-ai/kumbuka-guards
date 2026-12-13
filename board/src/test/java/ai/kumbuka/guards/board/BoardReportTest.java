/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.board;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.ProfileKind;
import ai.kumbuka.guards.core.ProfileManifest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The entry a consuming build writes about itself: of the probes its profile
 * binds, a probe that failed or did not run at all is failing, a probe that
 * was skipped is skipped with its reason, and a probe the profile does not
 * bind is in neither list. Every report of a probe from this build is read,
 * and a report an earlier build left is not.
 */
class BoardReportTest {

    private static final GuardProfile PROFILE =
        new GuardProfile(ProfileKind.SERVICE, "notes", "ai.kumbuka.notes", List.of(), Map.of());

    private static final ProfileManifest MANIFEST = ProfileManifest.parse(ProfileKind.SERVICE, ProfileManifest.HEADER
        + "\ntime.ClockUsageProbe\tevery\t"
        + "\nwire.IdempotencyProbe\tevery\tthe second test where the fixture names a remove"
        + "\nlayers.EntryPathProbe\tevery\t"
        + "\nwire.RequestIdProbe\tevery\t\n");

    /** When the build of these tests began: every report a test writes now is of this build. */
    private static final Instant BUILD_START = Instant.now().minus(Duration.ofHours(1));

    @TempDir
    Path build;

    @Test
    void sorts_the_bound_probes_by_their_reports() throws IOException {
        Path surefire = Files.createDirectories(build.resolve("target/surefire-reports"));
        Path failsafe = Files.createDirectories(build.resolve("target/failsafe-reports"));
        report(surefire, "ai.kumbuka.guards.statics.time.ClockUsageProbe", 1, 0, 0, null);
        report(surefire, "ai.kumbuka.guards.statics.layers.EntryPathProbe", 1, 1, 0, null);
        report(failsafe, "ai.kumbuka.guards.probes.wire.IdempotencyProbe", 2, 0, 1, "the probe fixture names no remove");
        report(failsafe, "ai.kumbuka.guards.probes.wire.RequestIdProbe", 1, 0, 0, null);
        report(surefire, "ai.kumbuka.guards.statics.refusals.SharedCodeTableProbe", 1, 1, 0, null);

        BoardEntry entry = entry(List.of(surefire, failsafe));

        assertThat(entry.failingProbes()).containsExactly("EntryPathProbe");
        assertThat(entry.skippedProbes())
            .containsExactly(new BoardEntry.SkippedProbe("IdempotencyProbe", "the probe fixture names no remove"));
        assertThat(entry.kitVersion()).isEqualTo("0.1.0");
        assertThat(entry.profile()).isEqualTo(ProfileKind.SERVICE);
    }

    @Test
    void a_bound_probe_that_did_not_run_is_failing() throws IOException {
        Path surefire = Files.createDirectories(build.resolve("target/surefire-reports"));
        report(surefire, "ai.kumbuka.guards.statics.time.ClockUsageProbe", 1, 0, 0, null);
        report(surefire, "ai.kumbuka.guards.statics.layers.EntryPathProbe", 1, 0, 0, null);
        report(surefire, "ai.kumbuka.guards.probes.wire.IdempotencyProbe", 2, 0, 0, null);

        assertThat(entry(List.of(surefire, build.resolve("target/failsafe-reports"))).failingProbes())
            .as("RED STATE, observed: a probe the profile binds and that left no report did not run, and is failing")
            .containsExactly("RequestIdProbe");
    }

    @Test
    void a_report_without_a_test_is_failing_and_a_skip_without_a_message_says_so() throws IOException {
        Path surefire = Files.createDirectories(build.resolve("target/surefire-reports"));
        report(surefire, "ai.kumbuka.guards.statics.time.ClockUsageProbe", 0, 0, 0, null);
        report(surefire, "ai.kumbuka.guards.statics.layers.EntryPathProbe", 1, 0, 1, "");
        report(surefire, "ai.kumbuka.guards.probes.wire.IdempotencyProbe", 2, 0, 0, null);
        report(surefire, "ai.kumbuka.guards.probes.wire.RequestIdProbe", 1, 0, 0, null);

        BoardEntry entry = entry(List.of(surefire));

        assertThat(entry.failingProbes()).containsExactly("ClockUsageProbe");
        assertThat(entry.skippedProbes()).singleElement().extracting(BoardEntry.SkippedProbe::reason)
            .isEqualTo("skipped without a reason in its report");
    }

    @Test
    void the_reason_of_a_probe_aborted_by_an_assumption_is_read_from_the_text_of_its_skip() throws IOException {
        Path surefire = Files.createDirectories(build.resolve("target/surefire-reports"));
        String className = "ai.kumbuka.guards.statics.layers.EntryPathProbe";
        Files.writeString(surefire.resolve("TEST-" + className + ".xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
            + "<testsuite name=\"" + className + "\" tests=\"1\" errors=\"0\" skipped=\"1\" failures=\"0\">\n"
            + "  <testcase name=\"case0\" classname=\"" + className + "\">"
            + "<skipped type=\"org.opentest4j.TestAbortedException\"><![CDATA[org.opentest4j.TestAbortedException: "
            + "not run against notes: the profile names no condition\n\tat org.junit.jupiter.api.Assumptions.assumeTrue"
            + "]]></skipped></testcase>\n</testsuite>\n");

        BoardEntry entry = entry(List.of(surefire));

        assertThat(entry.skippedProbes()).singleElement().extracting(BoardEntry.SkippedProbe::reason)
            .as("the reason as Surefire writes it for an aborted test, in the text of the element")
            .isEqualTo("not run against notes: the profile names no condition");
    }

    @Test
    void the_tool_writes_the_entry_and_with_check_fails_on_a_bound_probe_that_did_not_run() throws IOException {
        Files.createDirectories(build.resolve("src/test/resources"));
        Files.writeString(build.resolve("src/test/resources/kumbuka-guards.yaml"),
            "profile: router\nservice: router\nbasePackage: ai.kumbuka.router\n");
        String[] args = {"--repository", "Kumbuka-ai/platform", "--base", build.toString(), "--kit-version", "0.2.0"};

        BoardReport.main(args);
        BoardEntry written = new ObjectMapper().readValue(build.resolve(BoardReport.OUT).toFile(), BoardEntry.class);
        assertThat(written.repository()).isEqualTo("Kumbuka-ai/platform");
        assertThat(written.profile()).isEqualTo(ProfileKind.ROUTER);
        assertThat(written.failingProbes()).as("every probe of the router's manifest, none of which left a report")
            .hasSameSizeAs(ProfileManifest.of(ProfileKind.ROUTER).bindings())
            .contains("RefusalReasonFormProbe")
            .doesNotContain("SharedCodeTableProbe");

        String[] checked = {"--repository", "Kumbuka-ai/platform", "--base", build.toString(), "--kit-version", "0.2.0",
            "--check"};
        assertThatThrownBy(() -> BoardReport.main(checked))
            .as("RED STATE, observed: with --check a bound probe that did not run fails the build")
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("probe(s) the profile router binds did not pass in this build");
    }

    /**
     * Two reports of one probe in two report directories, both of this build:
     * the first passed, the second failed. The probe is failing; the second
     * report is not hidden behind the first.
     */
    @Test
    void a_probe_with_a_passed_and_a_failed_report_is_failing() throws IOException {
        Path surefire = Files.createDirectories(build.resolve("target/surefire-reports"));
        Path packaged = Files.createDirectories(build.resolve("target/surefire-reports-packaged"));
        Path failsafe = Files.createDirectories(build.resolve("target/failsafe-reports"));
        report(surefire, "ai.kumbuka.guards.statics.time.ClockUsageProbe", 1, 0, 0, null);
        report(surefire, "ai.kumbuka.guards.statics.layers.EntryPathProbe", 2, 0, 0, null);
        report(packaged, "ai.kumbuka.guards.statics.layers.EntryPathProbe", 2, 1, 0, null);
        report(failsafe, "ai.kumbuka.guards.probes.wire.IdempotencyProbe", 1, 0, 0, null);
        report(failsafe, "ai.kumbuka.guards.probes.wire.RequestIdProbe", 1, 0, 0, null);
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        BoardEntry entry = BoardReport.entry("Kumbuka-ai/kumbuka-notes", "0.1.0", PROFILE, MANIFEST,
            List.of(surefire, packaged, failsafe), BUILD_START, new PrintStream(out, true, StandardCharsets.UTF_8));

        assertThat(entry.failingProbes())
            .as("RED STATE, observed: reading the first report alone, the probe passed and the failure was lost")
            .containsExactly("EntryPathProbe");
        assertThat(out.toString(StandardCharsets.UTF_8)).contains("failed  EntryPathProbe: 1 of 2 test(s) failed ("
            + packaged.resolve("TEST-ai.kumbuka.guards.statics.layers.EntryPathProbe.xml") + ", one of 2 reports");
    }

    /** Of two passed reports of one probe it passes, and a skip in one of them makes it skipped, not passed. */
    @Test
    void a_probe_passes_only_where_every_report_of_it_passes() throws IOException {
        Path surefire = Files.createDirectories(build.resolve("target/surefire-reports"));
        Path failsafe = Files.createDirectories(build.resolve("target/failsafe-reports"));
        for (Path directory : List.of(surefire, failsafe)) {
            report(directory, "ai.kumbuka.guards.statics.time.ClockUsageProbe", 1, 0, 0, null);
            report(directory, "ai.kumbuka.guards.probes.wire.IdempotencyProbe", 1, 0, 0, null);
            report(directory, "ai.kumbuka.guards.probes.wire.RequestIdProbe", 1, 0, 0, null);
        }
        report(surefire, "ai.kumbuka.guards.statics.layers.EntryPathProbe", 1, 0, 0, null);
        report(failsafe, "ai.kumbuka.guards.statics.layers.EntryPathProbe", 1, 0, 1, "not here");

        BoardEntry entry = entry(List.of(surefire, failsafe));

        assertThat(entry.failingProbes()).isEmpty();
        assertThat(entry.skippedProbes()).extracting(BoardEntry.SkippedProbe::probe).containsExactly("EntryPathProbe");
    }

    /**
     * A passed report an earlier build left, of a probe that did not run in
     * this one: it does not count, and the probe did not run.
     */
    @Test
    void a_passed_report_of_an_earlier_build_does_not_count() throws IOException {
        Path surefire = Files.createDirectories(build.resolve("target/surefire-reports"));
        report(surefire, "ai.kumbuka.guards.statics.time.ClockUsageProbe", 1, 0, 0, null);
        report(surefire, "ai.kumbuka.guards.statics.layers.EntryPathProbe", 1, 0, 0, null);
        report(surefire, "ai.kumbuka.guards.probes.wire.IdempotencyProbe", 1, 0, 0, null);
        report(surefire, "ai.kumbuka.guards.probes.wire.RequestIdProbe", 1, 0, 0, null);
        writtenBefore(surefire.resolve("TEST-ai.kumbuka.guards.probes.wire.RequestIdProbe.xml"), BUILD_START);
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        BoardEntry entry = BoardReport.entry("Kumbuka-ai/kumbuka-notes", "0.1.0", PROFILE, MANIFEST,
            List.of(surefire), BUILD_START, new PrintStream(out, true, StandardCharsets.UTF_8));

        assertThat(entry.failingProbes()).containsExactly("RequestIdProbe");
        assertThat(out.toString(StandardCharsets.UTF_8))
            .contains("not run RequestIdProbe: no report of this build, only reports written before it began");
    }

    /**
     * The same through the tool as a build runs it, with no option beyond
     * those the README names: the build began when the process started, and a
     * passed report dated before that is no evidence. Every probe of the
     * router's manifest left a passed report of this build except one, whose
     * passed report is an earlier build's.
     */
    @Test
    void the_tool_takes_the_start_of_its_process_for_the_start_of_the_build() throws IOException {
        Files.createDirectories(build.resolve("src/test/resources"));
        Files.writeString(build.resolve("src/test/resources/kumbuka-guards.yaml"),
            "profile: router\nservice: router\nbasePackage: ai.kumbuka.router\n");
        Path surefire = Files.createDirectories(build.resolve("target/surefire-reports"));
        List<ProfileManifest.Binding> bindings = ProfileManifest.of(ProfileKind.ROUTER).bindings();
        for (ProfileManifest.Binding binding : bindings) {
            report(surefire, binding.className(), 1, 0, 0, null);
        }
        ProfileManifest.Binding stale = bindings.get(0);
        writtenBefore(surefire.resolve("TEST-" + stale.className() + ".xml"),
            Instant.ofEpochMilli(ManagementFactory.getRuntimeMXBean().getStartTime()));
        String[] args = {"--repository", "Kumbuka-ai/platform", "--base", build.toString(), "--kit-version", "0.2.0",
            "--check"};

        assertThatThrownBy(() -> BoardReport.main(args))
            .as("RED STATE, observed: the report of an earlier build counted as passed and the build was green")
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("1 probe(s) the profile router binds did not pass in this build: ["
                + stale.simpleName() + "]");

        String[] since = {"--repository", "Kumbuka-ai/platform", "--base", build.toString(), "--kit-version",
            "0.2.0", "--since", "2000-01-01T00:00:00Z", "--check"};
        BoardReport.main(since);
        BoardEntry written = new ObjectMapper().readValue(build.resolve(BoardReport.OUT).toFile(), BoardEntry.class);
        assertThat(written.failingProbes()).as("with --since before the old report, it counts again").isEmpty();
        assertThatThrownBy(() -> BoardReport.main(new String[] {"--repository", "Kumbuka-ai/platform", "--base",
                build.toString(), "--since", "yesterday"}))
            .hasMessageContaining("--since names the moment the build began as an ISO-8601 instant");
    }

    @Test
    void the_tool_refuses_what_it_cannot_read() {
        assertThatThrownBy(() -> BoardReport.main(new String[] {"--base", build.toString()}))
            .hasMessageContaining("--repository names the repository as owner/name");
        assertThatThrownBy(() -> BoardReport.main(new String[] {"--repo", "x/y"}))
            .hasMessageContaining("'--repo' is no option of BoardReport");
    }

    @Test
    void the_kit_version_is_the_version_the_build_wrote_into_the_artefact() {
        assertThat(BoardReport.kitVersion()).isEqualTo(System.getProperty("kumbuka.guards.version"));
    }

    private BoardEntry entry(List<Path> reports) {
        PrintStream log = new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8);
        return BoardReport.entry("Kumbuka-ai/kumbuka-notes", "0.1.0", PROFILE, MANIFEST, reports, BUILD_START, log);
    }

    /** Dates {@code report} back to before {@code moment}, as a report an earlier build left. */
    private static void writtenBefore(Path report, Instant moment) throws IOException {
        Files.setLastModifiedTime(report, FileTime.from(moment.minus(Duration.ofDays(1))));
    }

    /** A report as Surefire writes it: the suite with its counts, and its test cases. */
    private static void report(Path directory, String className, int tests, int failures, int skipped, String reason)
            throws IOException {
        StringBuilder cases = new StringBuilder();
        for (int i = 0; i < tests; i++) {
            cases.append("  <testcase name=\"case").append(i).append("\" classname=\"").append(className).append("\">");
            if (i < failures) {
                cases.append("<failure message=\"planted\"/>");
            } else if (i < failures + skipped) {
                cases.append("<skipped message=\"").append(reason).append("\"/>");
            }
            cases.append("</testcase>\n");
        }
        Files.writeString(directory.resolve("TEST-" + className + ".xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
            + "<testsuite name=\"" + className + "\" tests=\"" + tests + "\" errors=\"0\" skipped=\"" + skipped
            + "\" failures=\"" + failures + "\">\n" + cases + "</testsuite>\n");
    }
}
