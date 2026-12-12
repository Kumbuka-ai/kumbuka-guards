/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics;

/**
 * Reads Java source text as a lexer would: comments, string literals, text
 * blocks and character literals as what they are.
 *
 * <p>A pattern over lines gets both wrong. {@code "memory://"} holds a
 * {@code //} that starts no comment, and a class named in a Javadoc is a
 * reference, not a use. The text probes ask their questions of code, so they
 * read it through here.
 */
public final class JavaText {

    private JavaText() {
    }

    /** The source with every comment replaced by blanks; line breaks and literals are kept. */
    public static String withoutComments(String source) {
        return scan(source, true, false);
    }

    /** The source without comments and with the content of every literal blanked. */
    public static String withoutCommentsAndLiterals(String source) {
        return scan(source, true, true);
    }

    private static String scan(String source, boolean dropComments, boolean blankLiterals) {
        StringBuilder out = new StringBuilder(source.length());
        int n = source.length();
        int i = 0;
        while (i < n) {
            if (source.startsWith("//", i)) {
                int end = source.indexOf('\n', i);
                end = end < 0 ? n : end;
                append(out, source, i, end, dropComments);
                i = end;
            } else if (source.startsWith("/*", i)) {
                int end = source.indexOf("*/", i + 2);
                end = end < 0 ? n : end + 2;
                append(out, source, i, end, dropComments);
                i = end;
            } else if (source.startsWith("\"\"\"", i)) {
                int end = source.indexOf("\"\"\"", i + 3);
                end = end < 0 ? n : end + 3;
                literal(out, source, i, end, 3, blankLiterals);
                i = end;
            } else if (source.charAt(i) == '"' || source.charAt(i) == '\'') {
                int end = closing(source, i);
                literal(out, source, i, end, 1, blankLiterals);
                i = end;
            } else {
                out.append(source.charAt(i));
                i++;
            }
        }
        return out.toString();
    }

    /** One past the quote that closes the literal opened at {@code start}, or the end of its line. */
    static int closing(String source, int start) {
        char quote = source.charAt(start);
        int i = start + 1;
        while (i < source.length() && source.charAt(i) != quote && source.charAt(i) != '\n') {
            i += source.charAt(i) == '\\' ? 2 : 1;
        }
        return Math.min(i + 1, source.length());
    }

    private static void append(StringBuilder out, String source, int from, int to, boolean blank) {
        if (!blank) {
            out.append(source, from, to);
            return;
        }
        for (int i = from; i < to; i++) {
            out.append(source.charAt(i) == '\n' ? '\n' : ' ');
        }
    }

    private static void literal(StringBuilder out, String source, int from, int to, int quotes, boolean blank) {
        if (!blank || to - from < 2 * quotes) {
            out.append(source, from, to);
            return;
        }
        out.append(source, from, from + quotes);
        append(out, source, from + quotes, to - quotes, true);
        out.append(source, to - quotes, to);
    }
}
