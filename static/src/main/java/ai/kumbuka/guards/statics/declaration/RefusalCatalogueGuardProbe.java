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
import ai.kumbuka.guards.statics.ServiceClasses;
import ai.kumbuka.guards.statics.StartChecks;
import com.tngtech.archunit.core.domain.JavaClasses;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A code missing a message or a remedy refuses the start (C8.5): the start
 * check {@code surface.RefusalCatalogueGuard} exists and runs at the start,
 * and every code of the catalogue {@code surface.RefusalCode} is declared with
 * a message and a remedy.
 *
 * <p>The texts of a code live in the message bundles, which only the running
 * application renders, so the probe reads them where the service publishes
 * them: in the {@code reasons} of the declaration the build writes
 * ({@code settings.SourceTree.declaration}). Every constant of the enum has an
 * entry there with a {@code message_pattern}, at least one message whose
 * {@code template} is not blank, and a {@code remedy} that is not blank. The
 * codes are read from the enum, so a code cannot be added where this does not
 * see it.
 *
 * <p>C8.5 holds for every service, so this probe admits no declared departure.
 */
@ExtendWith(GuardProfileExtension.class)
public final class RefusalCatalogueGuardProbe {

    /** The start check of C8.5, relative to the base package. */
    public static final String START_CHECK = "surface.RefusalCatalogueGuard";

    @Test
    @SuppressWarnings("unchecked")
    void every_code_of_the_catalogue_has_a_message_and_a_remedy(GuardProfile profile) {
        Map<String, Object> declaration = DeclarationShape.read(
            DeclarationShapeProbe.declarationOf(profile, RefusalCatalogueGuardProbe.class));
        JavaClasses classes = GuardedClasses.of(profile);
        Findings findings = Findings.of(profile, RefusalCatalogueGuardProbe.class, "C8.5");
        StartChecks.require(classes, profile.basePackage(), START_CHECK, "C8.5", findings);
        Map<String, Map<String, Object>> reasons = new LinkedHashMap<>();
        if (declaration.get("reasons") instanceof List<?> declared) {
            for (Object entry : declared) {
                if (entry instanceof Map<?, ?> reason) {
                    reasons.put(String.valueOf(reason.get("reason")), (Map<String, Object>) reason);
                }
            }
        }
        String catalogue = profile.basePackage() + ".surface.RefusalCode";
        Optional<Class<?>> codes = ServiceClasses.find(classes, catalogue).filter(Class::isEnum);
        if (codes.isEmpty()) {
            findings.add(catalogue, "is absent or no enum; C8.5 keeps the catalogue of every service there");
        } else {
            for (Object constant : codes.get().getEnumConstants()) {
                String code = ((Enum<?>) constant).name();
                Map<String, Object> reason = reasons.get(code);
                if (reason == null) {
                    findings.add(code, "is a code of the catalogue and the declaration declares no reason for it");
                    continue;
                }
                if (blank(reason.get("message_pattern")) || !worded(reason.get("messages"))) {
                    findings.add(code, "is declared without a message");
                }
                if (blank(reason.get("remedy"))) {
                    findings.add(code, "is declared without a remedy");
                }
            }
        }
        findings.assertNoneAdmittingNoDeparture("every code of " + catalogue + " is declared with a message and a "
                + "remedy, and " + START_CHECK + " refuses the start otherwise",
            "Word the code in the refusal and remedy bundles, and keep " + START_CHECK + " observing the start.");
    }

    private static boolean worded(Object messages) {
        if (!(messages instanceof List<?> list) || list.isEmpty()) {
            return false;
        }
        return list.stream().allMatch(message -> message instanceof Map<?, ?> m && !blank(m.get("template")));
    }

    private static boolean blank(Object value) {
        return !(value instanceof String text) || text.isBlank();
    }
}
