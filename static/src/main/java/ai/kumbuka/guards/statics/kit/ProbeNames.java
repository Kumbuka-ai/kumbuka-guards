/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.kit;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The names a copy of a probe of the kit can carry: the simple name of every
 * probe, and of every guard of the services it replaces, as CATALOGUE.md lists
 * them in its column Origin.
 *
 * <p>The list is the resource {@code probe-names.tsv} beside this class, one
 * row per name and probe: the simple name, its kind ({@code probe} or
 * {@code predecessor}) and the probe of the catalogue it stands for, written
 * as the catalogue writes it ({@code time.ClockUsageProbe}). A test of the kit
 * holds the list against CATALOGUE.md in both directions.
 */
public final class ProbeNames {

    /** The resource of the list, relative to the class path root. */
    public static final String RESOURCE = "ai/kumbuka/guards/statics/kit/probe-names.tsv";

    private static final String HEADER = "name\tkind\tprobe";
    private static final Pattern NAME = Pattern.compile("[A-Z][A-Za-z0-9]*");
    private static final Pattern PROBE = Pattern.compile("[a-z]+\\.[A-Z][A-Za-z0-9]*Probe");

    /** Whether a name is a probe of the kit or a guard of the services a probe replaces. */
    public enum Kind {
        PROBE, PREDECESSOR
    }

    /**
     * One row of the list.
     *
     * @param name  the simple class name
     * @param kind  whether it names the probe or a guard it replaces
     * @param probe the probe, as the catalogue writes it
     */
    public record Entry(String name, Kind kind, String probe) {

        /** The simple name of the probe. */
        public String probeName() {
            return probe.substring(probe.indexOf('.') + 1);
        }

        /** The fully qualified name of the probe: the black-box probes in their artefact, the others in static. */
        public String probeClass() {
            return (probe.startsWith("wire.") || probe.startsWith("isolation.")
                ? "ai.kumbuka.guards.probes." : "ai.kumbuka.guards.statics.") + probe;
        }
    }

    private ProbeNames() {
    }

    /** The list the kit carries. */
    public static List<Entry> load() {
        try (InputStream in = ProbeNames.class.getClassLoader().getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException(RESOURCE + " is not on the class path of the kit");
            }
            return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Reads the list from its text, refusing every malformed line. */
    public static List<Entry> parse(String text) {
        String[] lines = text.split("\n", -1);
        if (!lines[0].equals(HEADER) || !lines[lines.length - 1].isEmpty()) {
            throw new IllegalStateException(RESOURCE + " does not open with its header or does not end with a line "
                + "ending");
        }
        List<Entry> entries = new ArrayList<>();
        for (int i = 1; i < lines.length - 1; i++) {
            String[] cells = lines[i].split("\t", -1);
            if (cells.length != 3 || !NAME.matcher(cells[0]).matches() || !PROBE.matcher(cells[2]).matches()) {
                throw new IllegalStateException(RESOURCE + " line " + (i + 1) + " is not <Name>\\t<kind>\\t<pkg.Probe>");
            }
            Kind kind = switch (cells[1]) {
                case "probe" -> Kind.PROBE;
                case "predecessor" -> Kind.PREDECESSOR;
                default -> throw new IllegalStateException(RESOURCE + " line " + (i + 1) + ": '" + cells[1]
                    + "' is no kind; write probe or predecessor");
            };
            Entry entry = new Entry(cells[0], kind, cells[2]);
            if (entries.contains(entry)) {
                throw new IllegalStateException(RESOURCE + " line " + (i + 1) + " stands twice");
            }
            entries.add(entry);
        }
        if (entries.stream().noneMatch(e -> e.kind() == Kind.PROBE)) {
            throw new IllegalStateException(RESOURCE + " names no probe");
        }
        return List.copyOf(entries);
    }
}
