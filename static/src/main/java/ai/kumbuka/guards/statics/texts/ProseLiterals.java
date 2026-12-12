/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.texts;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The string literals of prose in a Java source, and the call each stands in.
 *
 * <p>A small tokenizer rather than a pattern over lines, because the question
 * is structural: a sentence handed to a logger is a note for the operator, and
 * the same sentence handed to a refusal or kept in a constant can reach a
 * caller. Which of the two it is depends on the innermost open call around the
 * literal, and that spans lines and concatenations. Comments are skipped, and a
 * {@code //} inside a literal is part of the literal.
 *
 * <p>Prose is three or more words written with spaces and with a word in lower
 * case. <strong>Every word of a literal counts, not a run of them</strong>: a
 * number or a sign between words breaks no sentence, so {@code "send 3 entries
 * now"} is prose although no three words in it stand side by side. A name, a
 * path, a pattern, a key or a single word is not prose, so the vocabulary the
 * code has to spell -- argument names, codes, JSON keys -- never counts.
 */
public final class ProseLiterals {

    /** Three words or more: a sentence, or the start of one. */
    public static final int PROSE_WORDS = 3;

    private static final Pattern WORD = Pattern.compile("[A-Za-z][A-Za-z'-]*");

    private static final Pattern LOWER_WORD = Pattern.compile("\\b[a-z]{2,}\\b");

    private ProseLiterals() {
    }

    /**
     * One literal of prose.
     *
     * @param line      the line it starts on
     * @param text      the literal's content
     * @param call      the innermost call open around it, empty at none
     * @param construct whether that call is a {@code new}
     */
    public record Found(int line, String text, String call, boolean construct) {

        /** Whether the literal stands in one of the named calls or constructions. */
        public boolean within(Set<String> methods, Set<String> constructed) {
            return construct ? constructed.contains(call) : methods.contains(call);
        }
    }

    /** Every literal of prose in a source text. */
    public static List<Found> in(String source) {
        List<Found> found = new ArrayList<>();
        Deque<String[]> calls = new ArrayDeque<>();
        int line = 1;
        int i = 0;
        int n = source.length();
        while (i < n) {
            char c = source.charAt(i);
            if (c == '\n') {
                line++;
                i++;
            } else if (source.startsWith("//", i)) {
                while (i < n && source.charAt(i) != '\n') {
                    i++;
                }
            } else if (source.startsWith("/*", i)) {
                int end = source.indexOf("*/", i + 2);
                end = end < 0 ? n : end + 2;
                line += count(source, i, end);
                i = end;
            } else if (source.startsWith("\"\"\"", i)) {
                int end = source.indexOf("\"\"\"", i + 3);
                end = end < 0 ? n : end;
                collect(found, calls, line, source.substring(i + 3, end));
                line += count(source, i, end);
                i = end + 3;
            } else if (c == '"') {
                int end = i + 1;
                while (end < n && source.charAt(end) != '"' && source.charAt(end) != '\n') {
                    end += source.charAt(end) == '\\' ? 2 : 1;
                }
                collect(found, calls, line, source.substring(i + 1, Math.min(end, n)));
                i = end + 1;
            } else if (c == '\'') {
                int end = i + 1;
                while (end < n && source.charAt(end) != '\'' && source.charAt(end) != '\n') {
                    end += source.charAt(end) == '\\' ? 2 : 1;
                }
                i = end + 1;
            } else if (c == '(') {
                String[] call = callBefore(source, i);
                // A parenthesis that follows no name groups an expression and stands in the call around it.
                calls.push(call[0].isEmpty() && !calls.isEmpty() ? calls.peek() : call);
                i++;
            } else if (c == ')') {
                if (!calls.isEmpty()) {
                    calls.pop();
                }
                i++;
            } else {
                i++;
            }
        }
        return found;
    }

    /** Three words or more anywhere in the literal, a space among them. */
    public static boolean isProse(String text) {
        Matcher words = WORD.matcher(text);
        int count = 0;
        while (words.find()) {
            count++;
        }
        return count >= PROSE_WORDS && text.contains(" ") && LOWER_WORD.matcher(text).find();
    }

    private static void collect(List<Found> into, Deque<String[]> calls, int line, String text) {
        if (!isProse(text)) {
            return;
        }
        String[] call = calls.isEmpty() ? new String[] {"", ""} : calls.peek();
        into.add(new Found(line, text, call[0], "new".equals(call[1])));
    }

    /** The identifier before an opening parenthesis, and the word before that. */
    private static String[] callBefore(String source, int open) {
        int end = open;
        while (end > 0 && Character.isWhitespace(source.charAt(end - 1))) {
            end--;
        }
        int start = end;
        while (start > 0 && (Character.isJavaIdentifierPart(source.charAt(start - 1)) || source.charAt(start - 1) == '.')) {
            start--;
        }
        String name = source.substring(start, end);
        name = name.substring(name.lastIndexOf('.') + 1);
        int before = start;
        while (before > 0 && Character.isWhitespace(source.charAt(before - 1))) {
            before--;
        }
        int wordStart = before;
        while (wordStart > 0 && Character.isJavaIdentifierPart(source.charAt(wordStart - 1))) {
            wordStart--;
        }
        return new String[] {name, source.substring(wordStart, before)};
    }

    private static int count(String source, int from, int to) {
        int lines = 0;
        for (int at = from; at < to && at < source.length(); at++) {
            if (source.charAt(at) == '\n') {
                lines++;
            }
        }
        return lines;
    }
}
