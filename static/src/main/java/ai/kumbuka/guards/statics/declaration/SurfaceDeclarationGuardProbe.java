/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.declaration;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.GuardedClasses;
import ai.kumbuka.guards.statics.ProbeSettings;
import ai.kumbuka.guards.statics.StartChecks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A verb without a complete declaration refuses the start (C5.6): the start
 * check {@code surface.DeclarationGuard} exists and runs at the start, and the
 * declaration the service builds passes what that check checks.
 *
 * <p>The service's own check is observed refusing in its own tests, against
 * its own API; what the kit holds is the rule, against the declaration the
 * build writes ({@code settings.SourceTree.declaration}, read as
 * {@link DeclarationShapeProbe} reads it): the call names are distinct, every
 * call and every argument has a description, no call's description is longer
 * than the budget, and every refusal a call names is declared under
 * {@code reasons}. These are the four conditions C5.6 lists, and no more.
 *
 * <p>Settings: {@code descriptionBudget} (default 500: C5.6 names the budget
 * without a number, and 500 is the budget every service carries). C5.6 holds
 * for every service, so this probe admits no declared departure.
 */
@ExtendWith(GuardProfileExtension.class)
public final class SurfaceDeclarationGuardProbe {

    /** The start check of C5.6, relative to the base package. */
    public static final String START_CHECK = "surface.DeclarationGuard";

    @Test
    @SuppressWarnings("unchecked")
    void the_declaration_passes_the_start_check_and_the_start_check_runs(GuardProfile profile) {
        ProbeSettings settings = ProbeSettings.of(profile, SurfaceDeclarationGuardProbe.class.getSimpleName(),
            "descriptionBudget");
        int budget = settings.integer("descriptionBudget", 500);
        Map<String, Object> declaration = DeclarationShape.read(
            DeclarationShapeProbe.declarationOf(profile, SurfaceDeclarationGuardProbe.class));
        Findings findings = Findings.of(profile, SurfaceDeclarationGuardProbe.class, "C5.6");
        StartChecks.require(GuardedClasses.of(profile), profile.basePackage(), START_CHECK, "C5.6", findings);
        Set<String> reasons = new HashSet<>();
        if (declaration.get("reasons") instanceof List<?> declared) {
            for (Object entry : declared) {
                if (entry instanceof Map<?, ?> reason) {
                    reasons.add(String.valueOf(reason.get("reason")));
                }
            }
        }
        if (!(declaration.get("calls") instanceof List<?> calls) || calls.isEmpty()) {
            throw new AssertionError(SurfaceDeclarationGuardProbe.class.getSimpleName() + " against "
                + profile.service() + ": the declaration declares no call, so there is nothing to check");
        }
        Set<String> names = new HashSet<>();
        for (Object entry : calls) {
            Map<String, Object> call = entry instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
            String name = String.valueOf(call.get("call"));
            if (!names.add(name)) {
                findings.add(name, "is declared as the name of two calls");
            }
            String description = text(call.get("description"));
            if (description.isBlank()) {
                findings.add(name, "is declared without a description");
            } else if (description.length() > budget) {
                findings.add(name, "has a description of " + description.length() + " characters, over the budget "
                    + "of " + budget);
            }
            if (call.get("arguments") instanceof List<?> arguments) {
                for (Object item : arguments) {
                    Map<String, Object> argument = item instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
                    if (text(argument.get("description")).isBlank()) {
                        findings.add(name + " " + argument.get("name"), "is declared without a description");
                    }
                }
            }
            List<String> undeclared = new ArrayList<>();
            if (call.get("refusals") instanceof List<?> refusals) {
                refusals.stream().map(String::valueOf).filter(code -> !reasons.contains(code)).forEach(undeclared::add);
            }
            if (!undeclared.isEmpty()) {
                findings.add(name, "is declared to refuse with " + undeclared + ", which reasons does not declare");
            }
        }
        findings.assertNoneAdmittingNoDeparture("the declaration has distinct call names, a description for every call "
                + "and argument within the budget, and every refusal declared, and " + START_CHECK + " refuses the "
                + "start otherwise",
            "Complete the declaration of the verb the line names, and keep " + START_CHECK + " observing the start.");
    }

    private static String text(Object value) {
        return value instanceof String text ? text : "";
    }
}
