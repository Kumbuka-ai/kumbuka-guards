/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.tests;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.JavaText;
import ai.kumbuka.guards.statics.ProbeSettings;
import ai.kumbuka.guards.statics.SourceTree;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Every gate ships with an observed red run, marked {@code RED STATE} (C22.4).
 *
 * <h2>What counts as a gate</h2>
 *
 * A test class of the service that judges a rule rather than a behaviour:
 * every class with a test method in one of the gate packages (by default
 * {@code architecture}, under the base package), and every class with a test
 * method whose name carries one of the gate words (by default
 * {@code Architecture} and {@code Guard}). An ordinary unit test is no gate: it
 * fails when its subject is wrong, which is the whole of what it claims.
 *
 * <h2>What counts as an observed red run</h2>
 *
 * An assertion whose description carries the marker: a string literal handed
 * to {@code .as(}, over as many lines and concatenations as the description
 * runs, running on every build. The same words in a comment, in a field, or in
 * a literal no assertion carries are a claim, not an observation, and do not
 * count.
 *
 * <h2>Settings</h2>
 *
 * <ul>
 *   <li>{@code gatePackages}: the packages, relative to the base package, whose
 *       test classes are gates; default {@code architecture}.</li>
 *   <li>{@code gateWords}: the words in a class name that make it a gate;
 *       default {@code Architecture, Guard}.</li>
 *   <li>{@code marker}: default {@code RED STATE}.</li>
 *   <li>{@code minimumGates}: the fewest gates the probe must find; default 1.
 *       A service whose every gate is a probe of the kit sets it to 0, and the
 *       profile says so.</li>
 * </ul>
 *
 * <p>Departures are declared per gate, by its fully qualified name.
 */
@ExtendWith(GuardProfileExtension.class)
public final class RedStateAnnotationProbe {

    private static final Pattern DESCRIPTION = Pattern.compile("\\.as\\s*\\(");

    private static final Pattern TEST_METHOD = Pattern.compile("@(?:[\\w.]+\\.)?(?:Test|ParameterizedTest|"
        + "RepeatedTest|TestFactory|TestTemplate)\\b");

    @Test
    void every_gate_carries_an_observed_red_run(GuardProfile profile) {
        ProbeSettings settings = ProbeSettings.of(profile, RedStateAnnotationProbe.class.getSimpleName(),
            "gatePackages", "gateWords", "marker", "minimumGates");
        List<String> packages = settings.list("gatePackages", List.of("architecture"));
        List<String> words = settings.list("gateWords", List.of("Architecture", "Guard"));
        String marker = settings.string("marker", "RED STATE");
        int minimum = settings.integer("minimumGates", 1);
        SourceTree tree = SourceTree.of(profile);
        Path root = tree.testJava();
        Findings findings = Findings.of(profile, RedStateAnnotationProbe.class, "C22.4");
        int gates = 0;
        for (Path file : tree.testSources()) {
            String name = SourceTree.fqcn(root, file);
            String layer = tree.layerOf(root, file);
            String simple = name.substring(name.lastIndexOf('.') + 1);
            String code = SourceTree.code(file);
            boolean gate = packages.stream().anyMatch(p -> layer.equals(p) || layer.startsWith(p + "."))
                || words.stream().anyMatch(simple::contains);
            if (!gate || !TEST_METHOD.matcher(JavaText.withoutCommentsAndLiterals(code)).find()) {
                continue;
            }
            gates++;
            if (descriptions(code).stream().noneMatch(description -> description.contains(marker))) {
                findings.add(name, "judges a rule and carries no assertion whose description is marked " + marker);
            }
        }
        if (gates < minimum) {
            throw new AssertionError(RedStateAnnotationProbe.class.getSimpleName() + " against " + profile.service()
                + ": found " + gates + " gate(s) in the test tree, fewer than the " + minimum + " it reads at least; a "
                + "probe that finds no gate looks in the wrong place. Set settings.RedStateAnnotationProbe."
                + "gatePackages or gateWords, or minimumGates to the number the service has");
        }
        findings.assertNone("every gate carries an assertion, running on every build, whose description is marked "
                + marker,
            "Add an assertion whose description begins '" + marker + ", observed:' and which is required to find a "
                + "real violation, planted or in the tree; a gate never seen failing is one nobody has checked is "
                + "connected.");
    }

    /**
     * The text of every assertion description in a piece of code without
     * comments: the string literals in the argument of each {@code .as(},
     * joined. Literals are stepped over while looking for {@code .as(}, so a
     * source a gate plants as text does not count as the gate's own description.
     */
    static List<String> descriptions(String code) {
        List<String> found = new ArrayList<>();
        int i = 0;
        while (i < code.length()) {
            int literalEnd = endOfLiteral(code, i);
            if (literalEnd > i) {
                i = literalEnd;
            } else if (DESCRIPTION.matcher(code).region(i, code.length()).lookingAt()) {
                i = description(code, code.indexOf('(', i) + 1, found);
            } else {
                i++;
            }
        }
        return found;
    }

    private static int description(String code, int start, List<String> found) {
        StringBuilder text = new StringBuilder();
        int depth = 1;
        int i = start;
        while (i < code.length() && depth > 0) {
            int literalEnd = endOfLiteral(code, i);
            if (literalEnd > i) {
                if (code.charAt(i) == '"') {
                    int quotes = code.startsWith("\"\"\"", i) ? 3 : 1;
                    text.append(code, i + quotes, Math.max(i + quotes, literalEnd - quotes));
                }
                i = literalEnd;
                continue;
            }
            char c = code.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
            }
            i++;
        }
        found.add(text.toString());
        return i;
    }

    private static int endOfLiteral(String code, int i) {
        char c = code.charAt(i);
        if (code.startsWith("\"\"\"", i)) {
            int close = code.indexOf("\"\"\"", i + 3);
            return close < 0 ? code.length() : close + 3;
        }
        if (c != '"' && c != '\'') {
            return i;
        }
        int j = i + 1;
        while (j < code.length() && code.charAt(j) != c && code.charAt(j) != '\n') {
            j += code.charAt(j) == '\\' ? 2 : 1;
        }
        return Math.min(j + 1, code.length());
    }
}
