/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The migration lines of a service, read as Flyway applies them, and the
 * statements of a migration, read as PostgreSQL parses them.
 *
 * <p>The files of a line are ordered by the number of their version and then
 * of their step, not by their spelling, so {@code V10} follows {@code V9} and
 * {@code V16_1} stands between {@code V16} and {@code V17}. A file without the
 * form of a versioned migration is answered too, last, so a probe can refuse it
 * rather than never see it.
 */
public final class Migrations {

    /** A versioned migration as Flyway reads it: version, step where there is one, description. */
    private static final Pattern VERSIONED = Pattern.compile("V(\\d+)(?:_(\\d+))?__([^.]*)\\.sql");

    private Migrations() {
    }

    /**
     * One migration file.
     *
     * @param line    the directory of its line
     * @param file    its file name
     * @param version the number of its version, past every version where it has none
     * @param step    the number of its step within the version, 0 where it has none
     * @param text    its content
     */
    public record Migration(Path line, String file, int version, int step, String text) {

        /** The version as it is written in the file name: {@code V16_1}. */
        public String label() {
            return file.replaceFirst("__.*", "");
        }
    }

    /** Every line of the service, each in the order Flyway applies it; a line without a file is refused. */
    public static List<List<Migration>> lines(SourceTree tree) {
        List<List<Migration>> lines = new ArrayList<>();
        for (Path line : tree.migrationLines()) {
            List<Migration> migrations = read(line);
            if (migrations.isEmpty()) {
                throw new IllegalStateException("the migration line " + line + " holds no file; a probe over an "
                    + "empty line would pass whatever the migrations do");
            }
            lines.add(migrations);
        }
        return lines;
    }

    /** Every file of one line, in the order Flyway applies them. */
    public static List<Migration> read(Path line) {
        try (Stream<Path> files = Files.list(line)) {
            return files.filter(Files::isRegularFile)
                .map(file -> migration(line, file))
                .sorted(Comparator.comparingInt(Migration::version)
                    .thenComparingInt(Migration::step)
                    .thenComparing(Migration::file))
                .toList();
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
    }

    private static Migration migration(Path line, Path file) {
        String name = file.getFileName().toString();
        Matcher m = VERSIONED.matcher(name);
        int version = m.matches() ? Integer.parseInt(m.group(1)) : Integer.MAX_VALUE;
        int step = m.matches() && m.group(2) != null ? Integer.parseInt(m.group(2)) : 0;
        return new Migration(line, name, version, step, SourceTree.text(file));
    }

    /**
     * The statements of a migration, comments removed, each stripped: its text
     * cut at every semicolon outside a string, a quoted name and a
     * dollar-quoted body.
     */
    public static List<String> statements(String sql) {
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int n = sql.length();
        int i = 0;
        while (i < n) {
            char c = sql.charAt(i);
            if (sql.startsWith("--", i)) {
                int end = sql.indexOf('\n', i);
                i = end < 0 ? n : end;
                current.append(' ');
            } else if (sql.startsWith("/*", i)) {
                int end = sql.indexOf("*/", i + 2);
                i = end < 0 ? n : end + 2;
                current.append(' ');
            } else if (c == '\'' || c == '"') {
                int end = i + 1;
                while (end < n && !(sql.charAt(end) == c && (end + 1 >= n || sql.charAt(end + 1) != c))) {
                    end += sql.charAt(end) == c ? 2 : 1;
                }
                end = Math.min(end + 1, n);
                current.append(sql, i, end);
                i = end;
            } else if (c == '$' && dollarTag(sql, i) != null) {
                String tag = dollarTag(sql, i);
                int end = sql.indexOf(tag, i + tag.length());
                end = end < 0 ? n : end + tag.length();
                current.append(sql, i, end);
                i = end;
            } else if (c == ';') {
                add(statements, current);
                i++;
            } else {
                current.append(c);
                i++;
            }
        }
        add(statements, current);
        return statements;
    }

    /** The dollar-quote tag starting at {@code i} ({@code $$} or {@code $name$}), or null. */
    private static String dollarTag(String sql, int i) {
        int j = i + 1;
        while (j < sql.length() && (Character.isLetterOrDigit(sql.charAt(j)) || sql.charAt(j) == '_')) {
            j++;
        }
        if (j < sql.length() && sql.charAt(j) == '$' && (j == i + 1 || !Character.isDigit(sql.charAt(i + 1)))) {
            return sql.substring(i, j + 1);
        }
        return null;
    }

    private static void add(List<String> statements, StringBuilder current) {
        String statement = current.toString().strip();
        if (!statement.isEmpty()) {
            statements.add(statement);
        }
        current.setLength(0);
    }
}
