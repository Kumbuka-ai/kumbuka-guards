/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A tab-separated table the kit carries as a resource: the catalogue of the
 * contract's rules and the manifests of the profiles.
 *
 * <p>A line starting with {@code #} is a comment, a line starting with
 * {@code @} a statement about the table ({@code @contract}, {@code @section});
 * the first other line is the header, which must be the one the reader
 * expects, and every further line has exactly its columns. The text ends with
 * a line ending, and no line is blank.
 *
 * @param resource   the resource the table was read from, for messages
 * @param statements the {@code @} lines, split at tabs, without the {@code @}
 * @param rows       the rows below the header, split at tabs, with their line numbers
 */
record KitTable(String resource, List<List<String>> statements, List<Row> rows) {

    /**
     * One row of the table.
     *
     * @param line  the line number in the resource, from 1
     * @param cells the cells, as many as the header has columns
     */
    record Row(int line, List<String> cells) {

        String cell(int column) {
            return cells.get(column);
        }
    }

    /** Reads the class path resource {@code resource}, refusing it as {@link #parse} does. */
    static KitTable load(String resource, String header) {
        try (InputStream in = KitTable.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException(resource + " is not on the class path of the kit");
            }
            return parse(resource, new String(in.readAllBytes(), StandardCharsets.UTF_8), header);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Reads {@code text} as a table whose header is {@code header}, refusing every malformed line. */
    static KitTable parse(String resource, String text, String header) {
        String[] lines = text.split("\n", -1);
        if (!lines[lines.length - 1].isEmpty()) {
            throw new IllegalStateException(resource + " does not end with a line ending");
        }
        int columns = header.split("\t", -1).length;
        List<List<String>> statements = new ArrayList<>();
        List<Row> rows = new ArrayList<>();
        boolean headed = false;
        for (int i = 0; i < lines.length - 1; i++) {
            String line = lines[i];
            if (line.isBlank()) {
                throw new IllegalStateException(resource + " line " + (i + 1) + " is blank");
            }
            if (line.startsWith("#")) {
                continue;
            }
            if (line.startsWith("@")) {
                statements.add(List.of(line.substring(1).split("\t", -1)));
                continue;
            }
            if (!headed) {
                if (!line.equals(header)) {
                    throw new IllegalStateException(resource + " line " + (i + 1) + " is not the header '"
                        + header.replace("\t", "\\t") + "'");
                }
                headed = true;
                continue;
            }
            String[] cells = line.split("\t", -1);
            if (cells.length != columns) {
                throw new IllegalStateException(resource + " line " + (i + 1) + " has " + cells.length
                    + " cells where the header has " + columns);
            }
            rows.add(new Row(i + 1, Arrays.stream(cells).map(String::strip).toList()));
        }
        if (!headed) {
            throw new IllegalStateException(resource + " has no header '" + header.replace("\t", "\\t") + "'");
        }
        return new KitTable(resource, List.copyOf(statements), List.copyOf(rows));
    }

    /** The comma-separated values of a cell, without blanks; empty for an empty cell. */
    static List<String> list(String cell) {
        return Arrays.stream(cell.split(",")).map(String::strip).filter(v -> !v.isEmpty()).toList();
    }
}
