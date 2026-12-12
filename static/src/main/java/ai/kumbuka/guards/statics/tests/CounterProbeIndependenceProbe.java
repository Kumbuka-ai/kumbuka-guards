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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A conformance probe holds its expectation in the test tree and reaches
 * nothing of the production packages (C22.5, ADR-0039).
 *
 * <p>Every class of the test tree marked with the counter-probe annotation is
 * read as code, comments removed, and each of three ways a production type
 * reaches it is a finding: an import of a type the main tree declares, a fully
 * qualified name of one, and the simple name of a type the main tree declares
 * in the probe's own package, which needs no import at all. A type of the test
 * tree under the service's package, a fixture or a resource, is no production
 * type.
 *
 * <h2>Settings</h2>
 *
 * <ul>
 *   <li>{@code marker}: the simple name of the annotation that marks a
 *       counter-probe; default {@code CounterProbe}.</li>
 *   <li>{@code minimumProbes}: the fewest marked classes the probe must find,
 *       so that a marker nobody uses any more is not read as a clean tree;
 *       default 1.</li>
 * </ul>
 *
 * <p>Departures are declared per counter-probe, by its fully qualified name.
 */
@ExtendWith(GuardProfileExtension.class)
public final class CounterProbeIndependenceProbe {

    @Test
    void a_counter_probe_reaches_nothing_of_the_production_packages(GuardProfile profile) {
        ProbeSettings settings = ProbeSettings.of(profile, CounterProbeIndependenceProbe.class.getSimpleName(),
            "marker", "minimumProbes");
        Pattern marked = Pattern.compile("^\\s*@" + Pattern.quote(settings.string("marker", "CounterProbe")) + "\\b",
            Pattern.MULTILINE);
        int minimum = settings.integer("minimumProbes", 1);
        SourceTree tree = SourceTree.of(profile);
        Path test = tree.testJava();
        Path main = tree.mainJava();
        Findings findings = Findings.of(profile, CounterProbeIndependenceProbe.class, "C22.5");
        int probes = 0;
        for (Path file : tree.testSources()) {
            String code = SourceTree.code(file);
            if (!marked.matcher(JavaText.withoutCommentsAndLiterals(code)).find()) {
                continue;
            }
            probes++;
            String name = SourceTree.fqcn(test, file);
            offences(profile.basePackage(), SourceTree.packageOf(test, file), code, main)
                .forEach(offence -> findings.add(name, offence));
        }
        if (probes < minimum) {
            throw new AssertionError(CounterProbeIndependenceProbe.class.getSimpleName() + " (C22.5) against "
                + profile.service() + ": found " + probes + " class(es) marked @" + settings.string("marker",
                "CounterProbe") + " in the test tree, fewer than the " + minimum + " it reads at least. Mark every "
                + "conformance probe, or set settings." + CounterProbeIndependenceProbe.class.getSimpleName()
                + ".minimumProbes to the number the service has");
        }
        findings.assertNone("a counter-probe holds its expectation in the test tree and imports nothing from the "
                + "production packages",
            "Write the expectation in the test tree and read the production answer as data; a counter-probe "
                + "whose expectation comes from the artefact it checks agrees with it by construction.");
    }

    /** What reaches the probe {@code code} in package {@code pkg} from the main tree under {@code base}. */
    static List<String> offences(String base, String pkg, String code, Path main) {
        List<String> offences = new ArrayList<>();
        String bare = JavaText.withoutCommentsAndLiterals(code);
        Pattern imported = Pattern.compile("^\\s*import\\s+(?:static\\s+)?(" + Pattern.quote(base)
            + "\\.[\\w.]+)\\s*;", Pattern.MULTILINE);
        Matcher m = imported.matcher(bare);
        while (m.find()) {
            if (declaredInMain(main, m.group(1))) {
                offences.add("imports " + m.group(1));
            }
        }
        String body = imported.matcher(bare).replaceAll("").replaceAll("(?m)^\\s*package\\s+[\\w.]+\\s*;", "");
        Matcher qualified = Pattern.compile("\\b" + Pattern.quote(base) + "(?:\\.[a-z]\\w*)*\\.[A-Z]\\w*")
            .matcher(body);
        while (qualified.find()) {
            if (declaredInMain(main, qualified.group())) {
                offences.add("names " + qualified.group());
            }
        }
        Path own = main.resolve(pkg.replace('.', '/'));
        if (Files.isDirectory(own)) {
            for (Path type : SourceTree.javaFiles(own)) {
                if (!type.getParent().equals(own)) {
                    continue;
                }
                String simple = type.getFileName().toString().replace(".java", "");
                if (Pattern.compile("(?<![\\w.])" + Pattern.quote(simple) + "\\b").matcher(body).find()) {
                    offences.add("uses " + simple + " of its own package");
                }
            }
        }
        return offences;
    }

    /** Whether a name, or the type a member of it belongs to, is declared in the main tree. */
    private static boolean declaredInMain(Path main, String name) {
        String candidate = name;
        while (candidate.contains(".")) {
            if (Files.exists(main.resolve(candidate.replace('.', '/') + ".java"))) {
                return true;
            }
            candidate = candidate.substring(0, candidate.lastIndexOf('.'));
        }
        return false;
    }
}
