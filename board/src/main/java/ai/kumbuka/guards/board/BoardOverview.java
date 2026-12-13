/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.board;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Gathers the board entries of many repositories into one overview, in
 * Markdown and in JSON: per repository the kit version it pins, how many kit
 * versions among the entries are newer than that, its profile, and the
 * number and names of the probes that do not pass and of those skipped.
 *
 * <pre>
 * BoardOverview --out &lt;directory&gt; &lt;entry file or directory&gt;...
 * </pre>
 *
 * <p>Reads every file given and every {@code *.json} in every directory
 * given, without the network, and writes {@code overview.md} and
 * {@code overview.json} into the directory of {@code --out}. Two entries of
 * one repository are refused: the overview shows one build per repository.
 */
public final class BoardOverview {

    private static final ObjectMapper JSON = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    /**
     * The overview.
     *
     * @param newestKitVersion the newest kit version among the entries
     * @param repositories     one row per repository, ordered by its name
     */
    public record Overview(
            @JsonProperty("newestKitVersion") String newestKitVersion,
            @JsonProperty("repositories") List<Row> repositories) {

        public Overview {
            repositories = List.copyOf(repositories);
        }
    }

    /**
     * One repository of the overview.
     *
     * @param repository     the repository, {@code owner/name}
     * @param kitVersion     the kit version it pins
     * @param versionsBehind how many distinct kit versions among the entries are newer than it
     * @param profile        its profile, in its profile spelling
     * @param failingCount   how many bound probes do not pass
     * @param failingProbes  their simple names
     * @param skippedCount   how many bound probes were skipped
     * @param skippedProbes  the skipped probes with their reasons
     */
    public record Row(
            @JsonProperty("repository") String repository,
            @JsonProperty("kitVersion") String kitVersion,
            @JsonProperty("versionsBehind") int versionsBehind,
            @JsonProperty("profile") String profile,
            @JsonProperty("failingCount") int failingCount,
            @JsonProperty("failingProbes") List<String> failingProbes,
            @JsonProperty("skippedCount") int skippedCount,
            @JsonProperty("skippedProbes") List<BoardEntry.SkippedProbe> skippedProbes) {
    }

    private BoardOverview() {
    }

    /** Writes the overview of the entries given, as the class comment describes. */
    public static void main(String[] args) throws IOException {
        if (args.length < 3 || !args[0].equals("--out")) {
            throw new IllegalArgumentException("BoardOverview --out <directory> <entry file or directory>...");
        }
        Path out = Path.of(args[1]);
        List<BoardEntry> entries = new ArrayList<>();
        for (int i = 2; i < args.length; i++) {
            entries.addAll(read(Path.of(args[i])));
        }
        Overview overview = overview(entries);
        Files.createDirectories(out);
        Files.writeString(out.resolve("overview.json"), JSON.writeValueAsString(overview) + "\n");
        Files.writeString(out.resolve("overview.md"), markdown(overview));
        System.out.println("written " + out.resolve("overview.md") + " and " + out.resolve("overview.json")
            + " from " + entries.size() + " entries");
    }

    /** The entries in {@code path}: the file itself, or every {@code *.json} of the directory, in name order. */
    public static List<BoardEntry> read(Path path) {
        try {
            if (Files.isDirectory(path)) {
                try (Stream<Path> files = Files.list(path)) {
                    List<BoardEntry> entries = new ArrayList<>();
                    for (Path file : files.filter(f -> f.getFileName().toString().endsWith(".json")).sorted().toList()) {
                        entries.add(JSON.readValue(file.toFile(), BoardEntry.class));
                    }
                    return entries;
                }
            }
            if (!Files.isRegularFile(path)) {
                throw new IllegalArgumentException(path + " is neither an entry nor a directory of entries");
            }
            return List.of(JSON.readValue(path.toFile(), BoardEntry.class));
        } catch (IOException e) {
            throw new UncheckedIOException(path + " holds no readable board entry: " + e.getMessage(), e);
        }
    }

    /** The overview of {@code entries}; two entries of one repository are refused. */
    public static Overview overview(List<BoardEntry> entries) {
        if (entries.isEmpty()) {
            throw new IllegalArgumentException("no board entry given; an overview of nothing says nothing");
        }
        TreeSet<String> repositories = new TreeSet<>();
        for (BoardEntry entry : entries) {
            if (!repositories.add(entry.repository())) {
                throw new IllegalArgumentException("two entries of " + entry.repository()
                    + "; the overview shows one build per repository");
            }
        }
        TreeSet<String> versions = new TreeSet<>(KitVersions.ORDER);
        entries.forEach(entry -> versions.add(entry.kitVersion()));
        List<Row> rows = entries.stream()
            .sorted(Comparator.comparing(BoardEntry::repository))
            .map(entry -> new Row(entry.repository(), entry.kitVersion(),
                versions.tailSet(entry.kitVersion(), false).size(), entry.profile().yamlName(),
                entry.failingProbes().size(), entry.failingProbes(), entry.skippedProbes().size(),
                entry.skippedProbes()))
            .toList();
        return new Overview(versions.last(), rows);
    }

    /** The overview as Markdown. */
    public static String markdown(Overview overview) {
        StringBuilder out = new StringBuilder("# Conformance board\n\n");
        out.append("The newest kit version among the entries is `").append(overview.newestKitVersion())
            .append("`. Behind: how many kit versions among the entries are newer than the one the repository pins.\n\n");
        out.append("| Repository | Kit version | Behind | Profile | Failing | Failing probes | Skipped |\n");
        out.append("|---|---|---|---|---|---|---|\n");
        for (Row row : overview.repositories()) {
            out.append("| ").append(row.repository())
                .append(" | `").append(row.kitVersion()).append('`')
                .append(" | ").append(row.versionsBehind())
                .append(" | ").append(row.profile())
                .append(" | ").append(row.failingCount())
                .append(" | ").append(row.failingProbes().stream().map(p -> "`" + p + "`").collect(Collectors.joining(", ")))
                .append(" | ").append(row.skippedCount())
                .append(" |\n");
        }
        List<Row> skipping = overview.repositories().stream().filter(r -> r.skippedCount() > 0).toList();
        if (!skipping.isEmpty()) {
            out.append("\n## Skipped probes\n\n| Repository | Probe | Reason |\n|---|---|---|\n");
            for (Row row : skipping) {
                for (BoardEntry.SkippedProbe skipped : row.skippedProbes()) {
                    out.append("| ").append(row.repository()).append(" | `").append(skipped.probe()).append("` | ")
                        .append(Objects.toString(skipped.reason()).replace("|", "\\|")).append(" |\n");
                }
            }
        }
        return out.toString();
    }
}
