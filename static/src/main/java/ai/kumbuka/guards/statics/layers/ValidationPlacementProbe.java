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
import ai.kumbuka.guards.statics.SourceTree;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Form checks of a request body sit in the adapter: Bean Validation on the
 * adapter's payloads and nowhere else, and no constraint that has to know a
 * scope (C1.2, with the check order of C1.3).
 *
 * <p>A constraint on an entity surfaces from the flush, outside the typed
 * refusal model, as the server error the refusal model exists to prevent. And
 * Bean Validation fires before everything else, where the check order answers
 * {@code NOT_FOUND} for a scope the caller cannot see: a constraint that needs
 * to know a scope, a selector or a vocabulary turns the error path into a scope
 * enumerator.
 *
 * <p>Read from the sources as written, comments removed: a constraint that is
 * present in a file but does not resolve is still a constraint somebody wrote.
 * The constraints are the annotations of {@code jakarta.validation.constraints}
 * and {@code @Valid}; C1.2 places form checks in {@code adapter.payload} and
 * {@code adapter.mcp}, and a constraint anywhere else is a finding. A
 * constraint whose arguments name a scope, a selector, a vocabulary, a term or
 * an axis is a finding wherever it stands.
 *
 * <p>Departures are declared per class, by its fully qualified name.
 */
@ExtendWith(GuardProfileExtension.class)
public final class ValidationPlacementProbe {

    /** The packages C1.2 places form checks in. */
    public static final Set<String> FORM_CHECK_LAYERS = Set.of("adapter.payload", "adapter.mcp");

    static final Set<String> CONSTRAINTS = Set.of("NotNull", "NotBlank", "NotEmpty", "Size", "Min", "Max", "Pattern",
        "Positive", "PositiveOrZero", "Negative", "NegativeOrZero", "Past", "PastOrPresent", "Future",
        "FutureOrPresent", "Email", "AssertTrue", "AssertFalse", "Digits", "DecimalMin", "DecimalMax", "Null",
        "Valid");

    static final Set<String> SCOPE_WORDS = Set.of("scope", "selector", "vocabulary", "term", "axis");

    private static final Pattern ANNOTATION = Pattern.compile("@(?:jakarta\\.validation\\.(?:constraints\\.)?)?(\\w+)");

    @Test
    void bean_validation_stays_on_the_adapter_s_payloads(GuardProfile profile) {
        SourceTree tree = SourceTree.of(profile);
        Path root = tree.mainJava();
        Findings findings = Findings.of(profile, ValidationPlacementProbe.class, "C1.2");
        for (Path file : tree.mainSources()) {
            String layer = tree.layerOf(root, file);
            String name = SourceTree.fqcn(root, file);
            String code = SourceTree.code(file);
            for (String constraint : constraintsIn(code)) {
                if (!FORM_CHECK_LAYERS.contains(layer)) {
                    findings.add(name, "carries " + constraint + " outside " + FORM_CHECK_LAYERS);
                }
                if (scopeAware(constraint)) {
                    findings.add(name, "carries " + constraint + ", which has to know a scope to decide");
                }
            }
        }
        findings.assertNone("Bean Validation stands only on the adapter's payloads and knows no scope",
            "Put the form check on the payload, and the rule that needs the scope into the domain as a typed refusal, "
                + "decided after the scope has resolved.");
    }

    /** Every constraint annotation in the code, as written with its arguments. */
    static List<String> constraintsIn(String code) {
        List<String> found = new ArrayList<>();
        String bare = JavaText.withoutCommentsAndLiterals(code);
        Matcher at = ANNOTATION.matcher(bare);
        while (at.find()) {
            if (!CONSTRAINTS.contains(at.group(1))) {
                continue;
            }
            int end = at.end();
            if (end < code.length() && code.charAt(end) == '(') {
                int depth = 0;
                for (int i = end; i < code.length(); i++) {
                    if (bare.charAt(i) == '(') {
                        depth++;
                    } else if (bare.charAt(i) == ')' && --depth == 0) {
                        end = i + 1;
                        break;
                    }
                }
            }
            found.add(code.substring(at.start(), end).replaceAll("\\s+", " "));
        }
        return found;
    }

    /** Whether a written constraint names a scope, a selector or a vocabulary in its arguments. */
    static boolean scopeAware(String constraint) {
        int open = constraint.indexOf('(');
        if (open < 0) {
            return false;
        }
        String arguments = constraint.substring(open).toLowerCase(Locale.ROOT);
        return SCOPE_WORDS.stream().anyMatch(arguments::contains);
    }
}
