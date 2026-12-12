/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.templates;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.SourceTree;
import ai.kumbuka.guards.templates.CanonicalSource;
import ai.kumbuka.guards.templates.CanonicalSources;
import ai.kumbuka.guards.templates.ServiceName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;
import org.junit.jupiter.api.extension.ExtendWith;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Every copy of a canonical source in the service is the canonical source,
 * after the service name (C19.1, with C2.4, C5.3, C9.2, C13.2; ADR-0027).
 *
 * <p>The canonical sources are the resources of {@code kumbuka-guards-templates},
 * read through their checksum list, which vouches for each of them. For every
 * source, the copy is read from {@code settings.SourceTree.mainJava}, under the
 * directory of the profile's base package, at the source's copy path
 * ({@code tenancy/TenantBound.java} for {@code canonical/tenancy/tenancy/TenantBound.java}).
 * The copy is taken back by the one rewriting the kit documents -- the base
 * package in the package and import declarations, the service name at the
 * named site ({@link ServiceName}) -- and compared with the source byte for
 * byte. Nothing else is forgiven: not whitespace, not a comment, not the order
 * of the imports, not a line ending. Reported, with the path of the copy:
 *
 * <ol>
 *   <li>a copy that is missing;</li>
 *   <li>a copy that differs, with the first line that differs, as the copy
 *       should read it and as it reads -- a named site that names another
 *       service than the profile's is such a line.</li>
 * </ol>
 *
 * <p>A class of the package {@code tenancy} that has no canonical source is
 * reported as a note and not as a finding: C19.1 names the classes of the
 * template and "the remaining classes of the set as aligned", and does not
 * close the package against a class of the service's own.
 *
 * <p>The copies are written by the sync tool of {@code kumbuka-guards-templates}
 * (README.md). Settings: none of its own; the sources are read from
 * {@code settings.SourceTree.mainJava}. C19.1 closes the rule for the tenancy
 * template, and the other canonical sources are the classes the contract asks
 * to be alike in every service, so the probe admits no declared departure: a
 * service whose class has to differ has no canonical source for it, which is
 * a question of the classification, not of a departure.
 */
@ExtendWith(GuardProfileExtension.class)
public final class TemplateDriftProbe {

    @Test
    void every_copy_of_a_canonical_source_is_the_canonical_source_after_the_service_name(GuardProfile profile,
                                                                                         TestReporter reporter) {
        ServiceName name = ServiceName.of(profile.basePackage(), profile.service());
        Path base = SourceTree.of(profile).mainJava().resolve(profile.basePackage().replace('.', '/'));
        List<CanonicalSource> sources = CanonicalSources.load().all();
        Findings findings = Findings.of(profile, TemplateDriftProbe.class, "C19.1");
        for (CanonicalSource source : sources) {
            Path copy = base.resolve(source.copyPath()).normalize();
            String target = source.copyClass(name);
            if (!Files.isRegularFile(copy)) {
                findings.add(target, "missing: the copy of canonical/" + source.path() + " belongs at " + copy
                    + "; write it with the sync tool");
                continue;
            }
            String text = SourceTree.text(copy);
            if (!name.toCanonical(text).replaceAll("\\s+", "").equals(source.text().replaceAll("\\s+", ""))) {
                findings.add(target, "differs from canonical/" + source.path() + " at " + copy + ", "
                    + firstDifference(name, source.text(), text));
            }
        }
        notes(base, sources, reporter);
        findings.assertNoneAdmittingNoDeparture("every copy of a canonical source is present and is the canonical "
                + "source after the service name",
            "Write the copies with the sync tool of kumbuka-guards-templates and change no line of them; a change "
                + "to a copy belongs in the canonical source of the kit.");
    }

    /**
     * The first line where the copy and the canonical source part, as the copy
     * should read it and as it reads. The rewriting keeps lines one for one,
     * so line {@code n} of the copy is line {@code n} of the source.
     */
    static String firstDifference(ServiceName name, String canonical, String copy) {
        List<String> expected = lines(name.toCopy(canonical));
        List<String> back = lines(name.toCanonical(copy));
        List<String> found = lines(copy);
        List<String> source = lines(canonical);
        int shared = Math.min(source.size(), back.size());
        for (int i = 0; i < shared; i++) {
            if (!source.get(i).equals(back.get(i))) {
                return "first at line " + (i + 1) + ": expected '" + shown(expected.get(i)) + "', found '"
                    + shown(found.get(i)) + "'";
            }
        }
        if (back.size() < source.size()) {
            return "first at line " + (back.size() + 1) + ": expected '" + shown(expected.get(back.size()))
                + "', found the end of the copy";
        }
        return "first at line " + (source.size() + 1) + ": expected the end of the copy, found '"
            + shown(found.get(source.size())) + "'";
    }

    /** The lines of a text, each with its line ending, so that a changed ending is a changed line. */
    private static List<String> lines(String text) {
        List<String> lines = new ArrayList<>();
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\n') {
                lines.add(text.substring(start, i + 1));
                start = i + 1;
            }
        }
        if (start < text.length()) {
            lines.add(text.substring(start));
        }
        return lines;
    }

    private static String shown(String line) {
        String body = line.endsWith("\n") ? line.substring(0, line.length() - 1) : line;
        StringBuilder out = new StringBuilder();
        for (char c : body.toCharArray()) {
            switch (c) {
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> out.append(c);
            }
        }
        return line.endsWith("\n") ? out.toString() : out + "<no line ending>";
    }

    /** Publishes, as a note and not a finding, the classes of {@code tenancy} without a canonical source. */
    private static void notes(Path base, List<CanonicalSource> sources, TestReporter reporter) {
        Path tenancy = base.resolve("tenancy");
        if (!Files.isDirectory(tenancy)) {
            return;
        }
        Set<String> canonical = sources.stream().map(CanonicalSource::copyPath).collect(Collectors.toSet());
        Set<String> own = new TreeSet<>();
        for (Path file : SourceTree.javaFiles(tenancy)) {
            String relative = base.relativize(file).toString().replace('\\', '/');
            if (!canonical.contains(relative)) {
                own.add(relative);
            }
        }
        if (!own.isEmpty()) {
            reporter.publishEntry(TemplateDriftProbe.class.getSimpleName(), "note, no finding: the package tenancy "
                + "carries classes without a canonical source, which C19.1 does not close: " + own);
        }
    }
}
