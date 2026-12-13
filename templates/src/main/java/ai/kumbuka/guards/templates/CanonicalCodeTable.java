/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.templates;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The shared code table of C8.7 and its list of the members of {@code data},
 * as the canonical tables {@code canonical/refusal/shared-codes.tsv} and
 * {@code canonical/refusal/data-members.tsv} hold them.
 *
 * <p>The table is the contract's, transcribed row for row (canonical/README.md
 * names the commit of the contract it was taken from); it is no copy of any
 * service's catalogue. Each row carries, beside the code, the status and the
 * members of {@code data} beyond {@code attempted}, its binding: {@link
 * Binding#EVERY} where the contract gives every service the condition of the
 * row, {@link Binding#CONDITIONAL} where the condition arises only in a
 * service that has the thing it names (a hold, a lifecycle, a vocabulary).
 *
 * <p>Both tables are read through the checksum list, which must vouch for
 * them ({@link CanonicalSources#data}), and refused as a defect of the kit
 * where a header, a column, a code, a status, a binding or a member is
 * malformed, a code stands twice, or a row names a member the list lacks.
 */
public record CanonicalCodeTable(List<Row> rows, List<String> members) {

    /** The path of the code table below {@code canonical/}. */
    public static final String CODES = "refusal/shared-codes.tsv";

    /** The path of the list of members below {@code canonical/}. */
    public static final String MEMBERS = "refusal/data-members.tsv";

    private static final String CODES_HEADER = "code\tstatus\tbinding\tmembers\tcondition";
    private static final String MEMBERS_HEADER = "member";
    private static final Pattern CODE = Pattern.compile("[A-Z][A-Z0-9]*(_[A-Z0-9]+)+");
    private static final Pattern STATUS = Pattern.compile("[1-5][0-9][0-9]");
    private static final Pattern MEMBER = Pattern.compile("[a-z]+(_[a-z]+)*");

    /** Whether every service carries a row, or only one that has its condition. */
    public enum Binding {

        /** The contract gives every service the condition: no service is without the code. */
        EVERY,

        /** The condition arises only where the service has what it names. */
        CONDITIONAL
    }

    /**
     * One row of the code table.
     *
     * @param code      the code
     * @param status    its HTTP status
     * @param binding   whether every service carries it
     * @param members   the members of {@code data} the row names beyond {@code attempted}
     * @param condition the condition of the row, as the contract words it
     */
    public record Row(String code, int status, Binding binding, List<String> members, String condition) {

        public Row {
            members = List.copyOf(members);
        }
    }

    public CanonicalCodeTable {
        rows = List.copyOf(rows);
        members = List.copyOf(members);
    }

    /** The tables the kit carries, verified against the checksum list. */
    public static CanonicalCodeTable load() {
        return parse(CanonicalSources.data(CODES), CanonicalSources.data(MEMBERS));
    }

    /** The tables in {@code directory}, a directory laid out as {@code canonical/}. */
    public static CanonicalCodeTable load(Path directory) {
        return parse(CanonicalSources.data(directory, CODES), CanonicalSources.data(directory, MEMBERS));
    }

    /** The row of {@code code}, where the table has one. */
    public Optional<Row> row(String code) {
        return rows.stream().filter(r -> r.code().equals(code)).findFirst();
    }

    /** Reads both tables from their text, refusing every malformed line. */
    static CanonicalCodeTable parse(String codes, String members) {
        List<String> memberList = new ArrayList<>();
        List<String> memberLines = lines(MEMBERS, members, MEMBERS_HEADER);
        for (int i = 0; i < memberLines.size(); i++) {
            String member = memberLines.get(i);
            if (!MEMBER.matcher(member).matches()) {
                throw refused(MEMBERS, i, "'" + member + "' is no member name");
            }
            if (memberList.contains(member)) {
                throw refused(MEMBERS, i, member + " stands twice");
            }
            memberList.add(member);
        }
        List<Row> rows = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        List<String> codeLines = lines(CODES, codes, CODES_HEADER);
        for (int i = 0; i < codeLines.size(); i++) {
            String[] cells = codeLines.get(i).split("\t", -1);
            if (cells.length != 5) {
                throw refused(CODES, i, "has " + cells.length + " columns; the table has 5");
            }
            if (!CODE.matcher(cells[0]).matches()) {
                throw refused(CODES, i, "'" + cells[0] + "' is no code");
            }
            if (!seen.add(cells[0])) {
                throw refused(CODES, i, cells[0] + " stands twice");
            }
            if (!STATUS.matcher(cells[1]).matches()) {
                throw refused(CODES, i, "'" + cells[1] + "' is no HTTP status");
            }
            Binding binding = switch (cells[2]) {
                case "every" -> Binding.EVERY;
                case "conditional" -> Binding.CONDITIONAL;
                default -> throw refused(CODES, i, "'" + cells[2] + "' is no binding; write every or conditional");
            };
            List<String> named = cells[3].equals("-") ? List.of() : Arrays.asList(cells[3].split(","));
            for (String member : named) {
                if (!memberList.contains(member)) {
                    throw refused(CODES, i, "names " + member + ", which the list of members lacks");
                }
            }
            if (cells[4].isBlank()) {
                throw refused(CODES, i, "names no condition");
            }
            rows.add(new Row(cells[0], Integer.parseInt(cells[1]), binding, named, cells[4]));
        }
        return new CanonicalCodeTable(rows, memberList);
    }

    private static List<String> lines(String path, String text, String header) {
        List<String> lines = new ArrayList<>(Arrays.asList(text.split("\n", -1)));
        if (lines.isEmpty() || !lines.get(0).equals(header)) {
            throw new IllegalStateException("the canonical table " + path + " does not open with its header '"
                + header.replace("\t", "\\t") + "'");
        }
        if (!lines.get(lines.size() - 1).isEmpty()) {
            throw new IllegalStateException("the canonical table " + path + " does not end with a line ending");
        }
        List<String> body = lines.subList(1, lines.size() - 1);
        if (body.isEmpty()) {
            throw new IllegalStateException("the canonical table " + path + " holds no row");
        }
        return body;
    }

    private static IllegalStateException refused(String path, int row, String what) {
        return new IllegalStateException("the canonical table " + path + " line " + (row + 2) + " " + what);
    }
}
