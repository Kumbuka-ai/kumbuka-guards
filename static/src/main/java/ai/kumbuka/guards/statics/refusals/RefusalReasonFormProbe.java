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
import ai.kumbuka.guards.statics.ServiceClasses;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * A refusal code names its subject first and its state second:
 * {@code <SUBJECT>_<STATE>} (C8.6).
 *
 * <p>The codes are read from the enums themselves, so a code cannot be added
 * anywhere this does not see it: the nested {@code Reason} enum of every
 * exception type under the base package, the enum an exception type's
 * {@code reason()} answers, and the catalogue {@code surface.RefusalCode}
 * (C8.5), which every service carries.
 *
 * <p>A code is written in upper case with underscores, has at least two
 * segments, and its first segment is none of the shared negation list
 * {@code NOT}, {@code NOTHING}, {@code NO}, {@code NONE}, {@code ALREADY}. The
 * contract closes the list of exceptions -- {@code NOT_FOUND} (DEC-0042) and
 * {@code UNEXPECTED_FAILURE} (DEC-0043 R13) -- so this probe admits no declared
 * departure: a code that breaks the form is renamed, which is a change to the
 * published contract and decided there. Whether the subject is the right one
 * is a review criterion.
 */
@ExtendWith(GuardProfileExtension.class)
public final class RefusalReasonFormProbe {

    /** The first segments that name no subject. */
    public static final Set<String> NOT_A_SUBJECT = Set.of("NOT", "NOTHING", "NO", "NONE", "ALREADY");

    /** The closed list of C8.6. */
    public static final Set<String> FIXED_BY_A_NODE = Set.of("NOT_FOUND", "UNEXPECTED_FAILURE");

    private static final Pattern UPPER_SNAKE = Pattern.compile("[A-Z][A-Z0-9]*(_[A-Z0-9]+)*");

    @Test
    void every_refusal_code_names_a_subject_and_a_state(GuardProfile profile) {
        Findings findings = Findings.of(profile, RefusalReasonFormProbe.class, "C8.6");
        Map<String, Class<?>> enums = new LinkedHashMap<>();
        JavaClasses classes = GuardedClasses.of(profile);
        for (JavaClass type : classes) {
            if (!type.getSimpleName().endsWith("Exception")) {
                continue;
            }
            ServiceClasses.find(classes, type.getName() + "$Reason").filter(Class::isEnum)
                .ifPresent(reason -> enums.put(reason.getName(), reason));
            reasonAnswered(ServiceClasses.load(type)).ifPresent(reason -> enums.put(reason.getName(), reason));
        }
        String catalogue = profile.basePackage() + ".surface.RefusalCode";
        Optional<Class<?>> codes = ServiceClasses.find(classes, catalogue).filter(Class::isEnum);
        if (codes.isEmpty()) {
            findings.add(catalogue, "is absent or no enum; C8.5 keeps the catalogue of every service there");
        } else {
            enums.put(catalogue, codes.get());
        }
        int read = 0;
        for (Map.Entry<String, Class<?>> entry : enums.entrySet()) {
            for (Object constant : entry.getValue().getEnumConstants()) {
                read++;
                String code = ((Enum<?>) constant).name();
                String why = breaksTheForm(code);
                if (why != null) {
                    findings.add(code, why + " (" + entry.getKey() + ")");
                }
            }
        }
        if (read == 0 && codes.isPresent()) {
            throw new AssertionError(RefusalReasonFormProbe.class.getSimpleName() + " against " + profile.service()
                + ": no refusal code found, so there is nothing to judge");
        }
        findings.assertNoneAdmittingNoDeparture("every refusal code is <SUBJECT>_<STATE>, the subject named first",
            "Name the subject first and the state second, in upper case with underscores; NOT_FOUND and "
                + "UNEXPECTED_FAILURE are the only codes a node fixes otherwise.");
    }

    /** Why a code breaks the form, or null where it keeps it. */
    static String breaksTheForm(String code) {
        if (FIXED_BY_A_NODE.contains(code)) {
            return null;
        }
        if (!UPPER_SNAKE.matcher(code).matches()) {
            return "is not written in upper case with underscores";
        }
        String[] parts = code.split("_");
        if (parts.length < 2) {
            return "is one word: it names a state and no subject";
        }
        if (NOT_A_SUBJECT.contains(parts[0])) {
            return "leads with " + parts[0] + ", where the subject belongs";
        }
        return null;
    }

    private static Optional<Class<?>> reasonAnswered(Class<?> exception) {
        try {
            Class<?> answered = exception.getMethod("reason").getReturnType();
            return answered.isEnum() ? Optional.of(answered) : Optional.empty();
        } catch (NoSuchMethodException | LinkageError absent) {
            return Optional.empty();
        }
    }
}
