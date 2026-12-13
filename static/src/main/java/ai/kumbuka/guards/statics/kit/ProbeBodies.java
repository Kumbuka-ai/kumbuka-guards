/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.kit;

import ai.kumbuka.guards.statics.JavaText;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The body of a Java class as the copy check compares it: the sequence of its
 * tokens after a normalisation that a copy survives, cut into overlapping runs
 * of {@link #RUN} tokens.
 *
 * <p>The normalisation takes out what a copy changes without changing what it
 * checks: comments, the package and import declarations, the content of every
 * literal (a string, a text block, a character, each one token {@code S}; a
 * number, the token {@code N}), whitespace and line breaks, and the class's
 * own name, which becomes {@code SELF} wherever it stands. Every other
 * identifier and every keyword and operator is kept, so two classes share a
 * run only where they share ten tokens of code in a row.
 */
public final class ProbeBodies {

    /** The length of a run, in tokens. */
    public static final int RUN = 10;

    private static final Pattern DECLARATION = Pattern.compile("^\\s*(package|import)\\b.*$", Pattern.MULTILINE);
    private static final Pattern TYPE = Pattern.compile("\\b(?:class|interface|enum|record)\\s+([A-Za-z_$][\\w$]*)");
    private static final Pattern TOKEN = Pattern.compile(
        "\"\"\"[\\s\\S]*?\"\"\"|\"(?:\\\\.|[^\"\\\\\\n])*\"|'(?:\\\\.|[^'\\\\\\n])*'|[A-Za-z_$][\\w$]*|\\d[\\w.]*|\\S");

    private ProbeBodies() {
    }

    /** The simple names of every type the source declares, nested ones included, in their order. */
    public static List<String> declaredTypes(String source) {
        String code = JavaText.withoutCommentsAndLiterals(source);
        List<String> names = new ArrayList<>();
        Matcher m = TYPE.matcher(code);
        while (m.find()) {
            names.add(m.group(1));
        }
        return names;
    }

    /** The normalised tokens of a source. */
    public static List<String> tokens(String source) {
        String code = DECLARATION.matcher(JavaText.withoutComments(source)).replaceAll("");
        List<String> declared = declaredTypes(source);
        String own = declared.isEmpty() ? null : declared.get(0);
        List<String> tokens = new ArrayList<>();
        Matcher m = TOKEN.matcher(code);
        while (m.find()) {
            String token = m.group();
            char first = token.charAt(0);
            if (first == '"' || first == '\'') {
                tokens.add("S");
            } else if (Character.isDigit(first)) {
                tokens.add("N");
            } else if (token.equals(own)) {
                tokens.add("SELF");
            } else {
                tokens.add(token);
            }
        }
        return tokens;
    }

    /** The distinct runs of {@link #RUN} tokens of a source. */
    public static Set<String> runs(String source) {
        List<String> tokens = tokens(source);
        Set<String> runs = new HashSet<>();
        for (int i = 0; i + RUN <= tokens.size(); i++) {
            runs.add(String.join("\u0001", tokens.subList(i, i + RUN)));
        }
        return runs;
    }
}
