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
import ai.kumbuka.guards.statics.JavaText;
import ai.kumbuka.guards.statics.SourceTree;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A refusal is caught at the outermost edge only: {@code adapter.rest.RefusalMapper}
 * and {@code adapter.mcp.McpAdapter} (C8.2, ADR-0037).
 *
 * <p>A catch clause catches a refusal when it names one of the two refusal
 * types of C8.1, {@code <Service>Exception} and {@code SurfaceException}, or a
 * type both extend: {@code RuntimeException}, {@code Exception},
 * {@code Throwable}. The broad catch counts as much as the named one, because
 * it takes a refusal along with everything else, which is how a refusal comes
 * to be swallowed, re-dressed and answered from a layer in the middle. The
 * clauses are read from the main sources with comments and literals removed;
 * a multi-catch is read type by type.
 *
 * <p>The two edges are the contract's, held here by package and name.
 * Departures are declared per class, fully qualified (the top-level class of
 * the file): the tenancy aspect, whose interceptor runs around a call and may
 * catch broadly to unbind a tenant, is the departure a service declares with
 * its reason, rather than one this probe grants silently.
 */
@ExtendWith(GuardProfileExtension.class)
public final class RefusalCatchProbe {

    /** The two places a refusal may be caught, relative to the base package (C8.2). */
    public static final Set<String> EDGES = Set.of("adapter.rest.RefusalMapper", "adapter.mcp.McpAdapter");

    /** The types every refusal type extends. */
    public static final List<String> BROAD = List.of("RuntimeException", "Exception", "Throwable");

    private static final Pattern CATCH = Pattern.compile("\\bcatch\\s*\\(([^)]*)\\)");

    @Test
    void no_refusal_is_caught_outside_the_two_edges(GuardProfile profile) {
        SourceTree tree = SourceTree.of(profile);
        Set<String> catching = new LinkedHashSet<>(BROAD);
        catching.add(RefusalTypeProbe.upperCamel(profile.service()) + "Exception");
        catching.add("SurfaceException");
        Findings findings = Findings.of(profile, RefusalCatchProbe.class, "C8.2");
        Path root = tree.mainJava();
        for (Path file : tree.mainSources()) {
            String name = SourceTree.fqcn(root, file);
            if (EDGES.contains(SourceTree.layerOf(profile.basePackage(), name))) {
                continue;
            }
            Matcher clause = CATCH.matcher(JavaText.withoutCommentsAndLiterals(SourceTree.text(file)));
            while (clause.find()) {
                String declaration = clause.group(1).strip();
                int space = declaration.lastIndexOf(' ');
                if (space < 0) {
                    continue;
                }
                for (String type : declaration.substring(0, space).split("\\|")) {
                    String simple = type.strip().replaceFirst("^final\\s+", "");
                    simple = simple.substring(simple.lastIndexOf('.') + 1);
                    if (catching.contains(simple)) {
                        findings.add(name, "catches " + simple + " " + declaration.substring(space + 1).strip());
                    }
                }
            }
        }
        findings.assertNone("no class but RefusalMapper and McpAdapter catches a refusal type or a type every refusal "
                + "extends",
            "Let the refusal travel to RefusalMapper or McpAdapter, which map it to its envelope; catch the narrow "
                + "type the code means.");
    }
}
