/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.refusals;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.GuardedClasses;
import ai.kumbuka.guards.statics.ProbeSettings;
import ai.kumbuka.guards.statics.ServiceClasses;
import ai.kumbuka.guards.statics.SourceTree;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Every code the service declares is raised by a test with a marked value the
 * refusal must not give back, or is registered with the test that raises it
 * elsewhere (C8.8).
 *
 * <p>The declared codes are the constants of the catalogue
 * {@code surface.RefusalCode} (C8.5), read from the enum, so a code cannot be
 * added where this does not see it. The marked test is one test class of the
 * service's test tree that raises each code it can on the wire with a value it
 * then looks for in the answer; the codes it raises are read from its source
 * by the pattern the profile gives, whose first matching group is the code.
 * A code it cannot raise stands in the register {@code elsewhere} with the
 * test that raises it, and that test must name the code. The register goes
 * stale both ways, and both are reported: a code the marked test raises is
 * not registered too, and a registered test that does not name its code is no
 * test of it.
 *
 * <p>A declared code that no call raises -- the set of codes is part of the
 * published interface and changes only with the contract -- is a declared
 * departure with its reason, its target the code. A departure for a code a
 * test raises, or for a code the service does not declare, is reported as
 * stale.
 *
 * <p>Settings: {@code marked} (required; the test file, relative to the base
 * package of the test sources), {@code marker} (required; the name of the
 * constant that holds the marked value, which the marked test must carry),
 * {@code raised} (required; a regular expression), {@code elsewhere}
 * ({@code CODE=path, ...}, paths as {@code marked}), {@code minimumRaised}
 * (default 1, the floor of codes the marked test must be found raising).
 */
@ExtendWith(GuardProfileExtension.class)
public final class RefusalCoverageProbe {

    @Test
    void every_declared_code_is_raised_with_a_marked_value(GuardProfile profile) {
        ProbeSettings settings = ProbeSettings.of(profile, RefusalCoverageProbe.class.getSimpleName(), "marked",
            "marker", "raised", "elsewhere", "minimumRaised");
        Findings findings = Findings.of(profile, RefusalCoverageProbe.class, "C8.8");
        String catalogue = profile.basePackage() + ".surface.RefusalCode";
        Optional<Class<?>> codes = ServiceClasses.find(GuardedClasses.of(profile), catalogue).filter(Class::isEnum);
        String why = "C8.8 has every declared code raised by a marked test";
        Path tests = SourceTree.of(profile).testJava().resolve(profile.basePackage().replace('.', '/'));
        String markedName = settings.required("marked", why);
        Path markedFile = tests.resolve(markedName);
        if (!Files.isRegularFile(markedFile)) {
            throw new IllegalStateException("the marked test " + markedFile.toAbsolutePath().normalize() + " does not "
                + "exist; set settings.RefusalCoverageProbe.marked to the test that raises the codes");
        }
        String marked = SourceTree.code(markedFile);
        String marker = settings.required("marker", why);
        if (!marked.contains(marker)) {
            findings.add(markedName, "does not carry the marked value " + marker);
        }
        Set<String> raised = raisedIn(marked, settings.required("raised", why));
        int floor = settings.integer("minimumRaised", 1);
        if (raised.size() < floor) {
            throw new AssertionError(RefusalCoverageProbe.class.getSimpleName() + " against " + profile.service()
                + ": the marked test " + markedName + " is found raising " + raised.size() + " code(s), fewer than "
                + "the floor of " + floor + "; check settings.RefusalCoverageProbe.raised");
        }
        Map<String, String> elsewhere = register(settings.list("elsewhere", List.of()));
        if (codes.isEmpty()) {
            findings.add(catalogue, "is absent or no enum; C8.5 keeps the codes the service declares there");
        } else {
            Set<String> declared = new LinkedHashSet<>();
            for (Object constant : codes.get().getEnumConstants()) {
                declared.add(((Enum<?>) constant).name());
            }
            for (String code : declared) {
                if (!raised.contains(code) && !elsewhere.containsKey(code)) {
                    findings.add(code, "is declared, the marked test raises it in no case, and no other test is "
                        + "registered for it");
                }
            }
            elsewhere.forEach((code, test) -> {
                if (!declared.contains(code)) {
                    findings.add("elsewhere " + code, "is registered and the service does not declare it");
                }
            });
        }
        elsewhere.forEach((code, test) -> {
            if (raised.contains(code)) {
                findings.add("elsewhere " + code, "is raised by the marked test and registered elsewhere too");
            }
            Path file = tests.resolve(test);
            if (!Files.isRegularFile(file) || !SourceTree.code(file).contains(code)) {
                findings.add("elsewhere " + code, "is registered as raised by " + test + ", which does not name it");
            }
        });
        findings.assertNone("every code of " + catalogue + " is raised with a marked value, in " + markedName
                + " or a test registered for it",
            "Raise the code in the marked test with the marked value, register the test that raises it, or, where "
                + "no call raises it, declare that with its reason.");
    }

    /** The codes the marked test raises: the first matching group of every match of {@code pattern}. */
    static Set<String> raisedIn(String code, String pattern) {
        Pattern compiled;
        try {
            compiled = Pattern.compile(pattern);
        } catch (PatternSyntaxException e) {
            throw new IllegalStateException("settings.RefusalCoverageProbe.raised is no regular expression: "
                + e.getMessage(), e);
        }
        Set<String> raised = new LinkedHashSet<>();
        Matcher match = compiled.matcher(code);
        while (match.find()) {
            for (int group = 1; group <= match.groupCount(); group++) {
                if (match.group(group) != null) {
                    raised.add(match.group(group));
                    break;
                }
            }
        }
        return raised;
    }

    private static Map<String, String> register(List<String> entries) {
        Map<String, String> register = new LinkedHashMap<>();
        for (String entry : entries) {
            int equals = entry.indexOf('=');
            if (equals < 0) {
                throw new IllegalStateException("settings.RefusalCoverageProbe.elsewhere holds '" + entry
                    + "'; write each entry as CODE=path");
            }
            register.put(entry.substring(0, equals).strip(), entry.substring(equals + 1).strip());
        }
        return register;
    }
}
