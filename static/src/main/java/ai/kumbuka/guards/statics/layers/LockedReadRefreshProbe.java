/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.layers;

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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A write that depends on the current row locks it with
 * {@code PESSIMISTIC_WRITE} and refreshes it under the lock before deciding
 * (C11.1).
 *
 * <p>A locking query takes the lock on the current row, but where the
 * transaction already holds the entity the persistence context answers the
 * object read earlier and not what the query found; a conflict token compared
 * against it is compared against a row that may have moved.
 *
 * <h2>What counts</h2>
 *
 * A method of a class in {@code repository}, or in a package below it, locks
 * when its code names a pessimistic lock mode, calls {@code setLockMode}, or
 * carries a row-locking clause of SQL ({@code FOR UPDATE}, {@code FOR NO KEY
 * UPDATE}, {@code FOR SHARE}, {@code FOR KEY SHARE}). It refreshes when its
 * code calls {@code refresh} or one of the refreshing helpers of the setting,
 * or calls a method of the same class that refreshes. A locking method that
 * does not refresh is a finding.
 *
 * <p>Read from the sources, comments removed. Methods are matched by name, so
 * overloads share a verdict. The probe catches the omission it exists for -- a
 * locking method that answers what the context holds -- and not every wrong
 * refresh.
 *
 * <h2>Settings</h2>
 *
 * <ul>
 *   <li>{@code refreshCalls}: the names of the helpers that refresh under the
 *       lock, beside {@code refresh}; default {@code underLock}.</li>
 *   <li>{@code minimumLocking}: the fewest locking methods the probe must find,
 *       so that a walk of the wrong tree is not read as a clean one; default 1.</li>
 * </ul>
 *
 * <p>Departures are declared per method, as {@code fully.qualified.Class#method}.
 */
@ExtendWith(GuardProfileExtension.class)
public final class LockedReadRefreshProbe {

    private static final String REPOSITORY = "repository";

    private static final Pattern LOCKS = Pattern.compile(
        "PESSIMISTIC_|setLockMode\\s*+\\(|\\bFOR\\s++(?:NO\\s++KEY\\s++UPDATE|UPDATE|KEY\\s++SHARE|SHARE)\\b",
        Pattern.CASE_INSENSITIVE);

    private static final Pattern ANNOTATION = Pattern.compile("@\\w++(?:\\s*+\\([^)]*+\\))?");

    private static final Pattern CALLED_NAME = Pattern.compile("\\b(\\w++)\\s*+\\(");

    @Test
    void every_locking_read_answers_the_row_under_the_lock(GuardProfile profile) {
        ProbeSettings settings = ProbeSettings.of(profile, LockedReadRefreshProbe.class.getSimpleName(),
            "refreshCalls", "minimumLocking");
        List<String> helpers = settings.list("refreshCalls", List.of("underLock"));
        Pattern refreshes = refreshing(helpers);
        int minimum = settings.integer("minimumLocking", 1);
        SourceTree tree = SourceTree.of(profile);
        Path root = tree.mainJava();
        Findings findings = Findings.of(profile, LockedReadRefreshProbe.class, "C11.1");
        int locking = 0;
        for (Path file : tree.mainSources()) {
            String layer = tree.layerOf(root, file);
            if (!layer.equals(REPOSITORY) && !layer.startsWith(REPOSITORY + ".")) {
                continue;
            }
            Verdict verdict = verdictOn(SourceTree.code(file), refreshes);
            locking += verdict.locking().size();
            String type = SourceTree.fqcn(root, file);
            verdict.offenders().forEach(method -> findings.add(type + "#" + method,
                "locks a row and answers what the persistence context holds, without a refresh under the lock"));
        }
        if (locking < minimum) {
            throw new AssertionError(LockedReadRefreshProbe.class.getSimpleName() + " (C11.1) against "
                + profile.service() + ": found " + locking + " locking method(s) in " + REPOSITORY + ", fewer than the "
                + minimum + " it reads at least; a walk that finds no lock reads the wrong tree. Set "
                + "settings.LockedReadRefreshProbe.minimumLocking to the number the service has");
        }
        findings.assertNone("every locking read of the repository refreshes the row under the lock",
            "Answer the locked row through a refresh under the lock (" + String.join(", ", helpers)
                + " or EntityManager.refresh), so the decision reads the row as it stands.");
    }

    /** The locking methods of one class, and those among them that do not refresh. */
    record Verdict(List<String> locking, List<String> offenders) {
    }

    static Pattern refreshing(List<String> helpers) {
        StringBuilder pattern = new StringBuilder("\\.refresh\\s*+\\(");
        helpers.forEach(helper -> pattern.append("|\\b").append(Pattern.quote(helper)).append("\\b"));
        return Pattern.compile(pattern.toString());
    }

    /** The verdict on one class's code, comments removed. */
    static Verdict verdictOn(String code, Pattern refreshes) {
        List<Method> methods = methods(code);
        Set<String> refreshing = new HashSet<>();
        for (Method m : methods) {
            if (refreshes.matcher(JavaText.withoutCommentsAndLiterals(m.body())).find()) {
                refreshing.add(m.name());
            }
        }
        boolean grew = true;
        while (grew) {
            grew = false;
            for (Method m : methods) {
                if (!refreshing.contains(m.name()) && calls(JavaText.withoutCommentsAndLiterals(m.body()), refreshing)) {
                    refreshing.add(m.name());
                    grew = true;
                }
            }
        }
        List<String> locking = new ArrayList<>();
        List<String> offenders = new ArrayList<>();
        for (Method m : methods) {
            if (LOCKS.matcher(m.body()).find()) {
                locking.add(m.name());
                if (!refreshing.contains(m.name())) {
                    offenders.add(m.name());
                }
            }
        }
        return new Verdict(locking, offenders);
    }

    private record Method(String name, String body) {
    }

    private static boolean calls(String body, Set<String> names) {
        Matcher called = CALLED_NAME.matcher(body);
        while (called.find()) {
            if (names.contains(called.group(1))) {
                return true;
            }
        }
        return false;
    }

    /**
     * The methods declared directly in the top-level class, each with its body.
     * Braces are counted on a copy with the literals blanked, so a brace inside
     * a string does not end a method; the body handed out keeps its literals,
     * where the SQL is.
     */
    private static List<Method> methods(String code) {
        String shape = JavaText.withoutCommentsAndLiterals(code);
        List<Method> methods = new ArrayList<>();
        int depth = 0;
        int headerStart = 0;
        int bodyStart = -1;
        String name = null;
        for (int i = 0; i < shape.length(); i++) {
            char c = shape.charAt(i);
            if (c == '{') {
                if (depth == 1) {
                    name = methodName(shape.substring(headerStart, i));
                    bodyStart = i;
                }
                depth++;
                if (depth == 1) {
                    headerStart = i + 1;
                }
            } else if (c == '}') {
                depth--;
                if (depth == 1) {
                    if (name != null) {
                        methods.add(new Method(name, code.substring(bodyStart, i + 1)));
                    }
                    name = null;
                    headerStart = i + 1;
                }
            } else if (c == ';' && depth == 1) {
                headerStart = i + 1;
            }
        }
        return methods;
    }

    private static String methodName(String header) {
        Matcher m = CALLED_NAME.matcher(ANNOTATION.matcher(header).replaceAll(" "));
        return m.find() ? m.group(1) : null;
    }
}
