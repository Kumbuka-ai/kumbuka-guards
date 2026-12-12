/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.tenancy;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.GuardedClasses;
import ai.kumbuka.guards.statics.SourceTree;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.nio.file.Path;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Where raw SQL may be issued, and what has to stand beside it (C17.2, with
 * C17.1 and C19.4).
 *
 * <p>Three statements over the main sources, comments removed:
 *
 * <ol>
 *   <li><strong>Raw SQL runs under {@code @TenantBound}.</strong> The ORM's
 *       tenant filter does not rewrite raw SQL, so its only protection is the
 *       row-level policy, which applies where the session setting was bound,
 *       and that happens in {@code tenancy.TenantBound} methods. A class that
 *       issues raw SQL carries the annotation, on the class or on a method --
 *       read from the compiled class, never from the text, so a comment naming
 *       it counts for nothing.</li>
 *   <li><strong>Native SQL lives in {@code repository}</strong> and its
 *       subpackages, and in the two tenancy classes C17.1 names,
 *       {@code TenantDatabaseBinding} and {@code TenantMigrationCallback}. The
 *       same two need no binding: they are the binding.</li>
 *   <li><strong>Every class that issues native SQL carries its count of
 *       native statements and its written reason.</strong> The reason is a
 *       declared departure with the target {@code <class> native <count>}; a
 *       statement added or removed changes the count, the target no longer
 *       matches, and the reason is read again.</li>
 * </ol>
 *
 * <p>Raw SQL is a use of {@code createNativeQuery}, {@code getConnection},
 * {@code createStatement} or {@code prepareStatement}; a native statement is
 * one of {@code createNativeQuery(}, {@code .createStatement(},
 * {@code .prepareStatement(} (C17.2 counts statements; a connection fetched to
 * prepare one is no second statement).
 *
 * <p>Departures are declared as {@code <class> native <count>} (the reason of
 * C17.2), {@code <class> outside repository}, {@code <class> unbound}, each
 * with the class fully qualified.
 */
@ExtendWith(GuardProfileExtension.class)
public final class RawSqlArchitectureProbe {

    /** The two tenancy classes C17.1 names, relative to the base package. */
    public static final Set<String> TENANCY_EXCEPTIONS = Set.of("tenancy.TenantDatabaseBinding",
        "tenancy.TenantMigrationCallback");

    private static final Pattern RAW = Pattern.compile(
        "createNativeQuery|\\.getConnection\\(|\\.createStatement\\(|\\.prepareStatement\\(");

    private static final Pattern STATEMENT = Pattern.compile(
        "createNativeQuery\\(|\\.createStatement\\(|\\.prepareStatement\\(");

    @Test
    void raw_sql_is_bound_confined_counted_and_reasoned(GuardProfile profile) {
        SourceTree tree = SourceTree.of(profile);
        JavaClasses classes = GuardedClasses.of(profile);
        String base = profile.basePackage();
        String bound = base + ".tenancy.TenantBound";
        Findings findings = Findings.of(profile, RawSqlArchitectureProbe.class, "C17.2");
        Path root = tree.mainJava();
        for (Path file : tree.mainSources()) {
            String code = SourceTree.code(file);
            if (!RAW.matcher(code).find()) {
                continue;
            }
            String name = SourceTree.fqcn(root, file);
            String relative = SourceTree.layerOf(base, name);
            boolean tenancyException = TENANCY_EXCEPTIONS.contains(relative);
            if (!tenancyException) {
                if (!classes.contain(name)) {
                    findings.add(name + " unbound", "issues raw SQL and its class is not among the compiled classes, "
                        + "so its binding cannot be read");
                } else if (!isBound(classes.get(name), bound)) {
                    findings.add(name + " unbound", "issues raw SQL without an applied @TenantBound, on the class or "
                        + "a method");
                }
            }
            int statements = count(code);
            if (statements == 0) {
                continue;
            }
            String layer = relative.contains(".") ? relative.substring(0, relative.lastIndexOf('.')) : "";
            if (!tenancyException && !layer.equals("repository") && !layer.startsWith("repository.")) {
                findings.add(name + " outside repository", "issues native SQL in " + (layer.isEmpty()
                    ? "the base package" : layer) + "; native SQL lives in repository");
            }
            findings.add(name + " native " + statements, "issues " + statements + " native statement(s); C17.2 "
                + "lists each such class with its count and the reason JPQL does not serve");
        }
        findings.assertNone("raw SQL runs under @TenantBound, native SQL lives in repository and the two tenancy "
                + "classes, and every class that issues it is declared with its count and reason",
            "Annotate the class with @TenantBound, move the statement into repository, and declare the class with "
                + "its count of native statements and the reason JPQL does not serve.");
    }

    private static boolean isBound(JavaClass type, String bound) {
        return type.isAnnotatedWith(bound) || type.getMethods().stream().anyMatch(m -> m.isAnnotatedWith(bound));
    }

    private static int count(String code) {
        Matcher match = STATEMENT.matcher(code);
        int count = 0;
        while (match.find()) {
            count++;
        }
        return count;
    }
}
