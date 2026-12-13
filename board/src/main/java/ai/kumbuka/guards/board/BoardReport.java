/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.board;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfiles;
import ai.kumbuka.guards.core.ProfileManifest;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Writes the board entry of one consuming build: the repository, the version
 * of the kit it pins, the profile it declares, and, of the probes the manifest
 * of that profile binds, those that do not pass and those that were skipped.
 *
 * <p>It runs in the consuming build after the probes, on the test class path
 * that holds the profile artefact, and reads what Surefire and Failsafe wrote:
 *
 * <pre>
 * BoardReport --repository Kumbuka-ai/kumbuka-memory [--base &lt;module dir&gt;]
 *             [--profile src/test/resources/kumbuka-guards.yaml]
 *             [--reports target/surefire-reports,target/surefire-reports-packaged,target/failsafe-reports]
 *             [--out target/kumbuka-guards/board-entry.json] [--kit-version &lt;version&gt;]
 *             [--since &lt;ISO-8601 instant&gt;] [--check]
 * </pre>
 *
 * <p>Relative paths are resolved against {@code --base}, by default the
 * directory the tool runs in. The kit version is the version of this
 * artefact, which is the version the build pins, unless {@code --kit-version}
 * names another. A bound probe without a report did not run and is failing,
 * as is one whose report holds a failure, an error or no test; a bound probe
 * whose report holds a skipped test and no failure is skipped, with the reason
 * the report gives. With {@code --check} the tool fails after writing the
 * entry where a bound probe is failing: a probe the profile binds and that
 * does not run is red.
 *
 * <p>A report counts only where this build wrote it. The build began, by
 * default, when the Java process the tool runs in started: run as the
 * README shows it, through {@code exec:java} inside the Maven process, that is
 * the start of the build, before any test ran, and a report written earlier
 * was left by an earlier build and is not read. {@code --since} names the
 * moment instead, for a tool started apart from the build or a build in a
 * process that outlives it. Where several reports of this build stand for one
 * probe, each is read, and the probe passes only where every one passes.
 */
public final class BoardReport {

    /** The default report directories, relative to the module. */
    public static final List<String> REPORTS = List.of(
        "target/surefire-reports", "target/surefire-reports-packaged", "target/failsafe-reports");

    /** The default entry, relative to the module. */
    public static final String OUT = "target/kumbuka-guards/board-entry.json";

    private static final ObjectMapper JSON = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    private BoardReport() {
    }

    /** Writes the entry of the build, as the class comment describes; fails on a refused argument. */
    public static void main(String[] args) throws IOException {
        Map<String, String> options = options(args);
        Path base = Path.of(options.getOrDefault("base", "."));
        String repository = options.get("repository");
        if (repository == null || !repository.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")) {
            throw new IllegalArgumentException("--repository names the repository as owner/name, e.g. "
                + "Kumbuka-ai/kumbuka-memory");
        }
        GuardProfile profile = GuardProfiles.load(base.resolve(
            options.getOrDefault("profile", "src/test/resources/" + GuardProfiles.DEFAULT_RESOURCE)));
        List<Path> reports = Arrays.stream(options.getOrDefault("reports", String.join(",", REPORTS)).split(","))
            .map(String::strip).filter(p -> !p.isEmpty()).map(base::resolve).toList();
        String kitVersion = options.containsKey("kit-version") ? options.get("kit-version") : kitVersion();
        Instant since = options.containsKey("since") ? since(options.get("since")) : processStart();
        BoardEntry entry = entry(repository, kitVersion, profile, ProfileManifest.of(profile.profile()), reports,
            since, System.out);
        Path out = base.resolve(options.getOrDefault("out", OUT));
        write(entry, out);
        System.out.println("written " + out);
        if (options.containsKey("check") && !entry.failingProbes().isEmpty()) {
            throw new IllegalStateException(entry.failingProbes().size() + " probe(s) the profile "
                + profile.profile().yamlName() + " binds did not pass in this build: " + entry.failingProbes()
                + ". A bound probe that fails or does not run is red; see " + out);
        }
    }

    /**
     * The entry of a build whose profile {@code profile} binds the probes of
     * {@code manifest}, from the reports in {@code reports} written at or
     * after {@code since}, the moment the build began; every bound probe's
     * outcome is printed to {@code log}, one line each.
     */
    public static BoardEntry entry(String repository, String kitVersion, GuardProfile profile,
            ProfileManifest manifest, List<Path> reports, Instant since, PrintStream log) {
        ProbeReports read = new ProbeReports(reports, since);
        List<String> failing = new ArrayList<>();
        List<BoardEntry.SkippedProbe> skipped = new ArrayList<>();
        for (ProfileManifest.Binding binding : manifest.bindings()) {
            ProbeReports.Outcome outcome = read.outcome(binding.className());
            switch (outcome.verdict()) {
                case PASSED -> log.println("passed  " + binding.simpleName());
                case SKIPPED -> {
                    log.println("skipped " + binding.simpleName() + ": " + outcome.detail());
                    skipped.add(new BoardEntry.SkippedProbe(binding.simpleName(), outcome.detail()));
                }
                case FAILED -> {
                    log.println("failed  " + binding.simpleName() + ": " + outcome.detail());
                    failing.add(binding.simpleName());
                }
                case NOT_RUN -> {
                    log.println("not run " + binding.simpleName() + ": " + outcome.detail());
                    failing.add(binding.simpleName());
                }
            }
        }
        return new BoardEntry(repository, kitVersion, profile.profile(), failing, skipped);
    }

    /** Writes {@code entry} to {@code out} in its JSON form, creating the directory. */
    public static void write(BoardEntry entry, Path out) throws IOException {
        if (out.getParent() != null) {
            Files.createDirectories(out.getParent());
        }
        Files.writeString(out, JSON.writeValueAsString(entry) + "\n");
    }

    /** The version of the kit this artefact belongs to. */
    public static String kitVersion() {
        try (InputStream in = BoardReport.class.getResourceAsStream("kit.properties")) {
            if (in == null) {
                throw new IllegalStateException("kit.properties is missing from the artefact of the board");
            }
            Properties properties = new Properties();
            properties.load(in);
            String version = properties.getProperty("version", "");
            if (version.isBlank() || version.contains("${")) {
                throw new IllegalStateException("kit.properties carries no version written by the build: '"
                    + version + "'");
            }
            return version.strip();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** When the Java process this tool runs in started: through {@code exec:java}, the start of the build. */
    static Instant processStart() {
        return Instant.ofEpochMilli(ManagementFactory.getRuntimeMXBean().getStartTime());
    }

    private static Instant since(String value) {
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("--since names the moment the build began as an ISO-8601 instant, "
                + "e.g. 2026-12-13T15:00:00Z; '" + value + "' is none");
        }
    }

    /** {@code --name value} pairs and the switch {@code --check}; anything else is refused. */
    static Map<String, String> options(String[] args) {
        List<String> known = List.of("repository", "base", "profile", "reports", "out", "kit-version", "since");
        Map<String, String> options = new LinkedHashMap<>();
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (arg.equals("--check")) {
                options.put("check", "true");
                continue;
            }
            String name = arg.startsWith("--") ? arg.substring(2) : "";
            if (!known.contains(name) || i + 1 >= args.length) {
                throw new IllegalArgumentException("'" + arg + "' is no option of BoardReport, or has no value; "
                    + "it takes --" + String.join(", --", known) + " with a value, and --check");
            }
            options.put(name, args[++i]);
        }
        return options;
    }
}
