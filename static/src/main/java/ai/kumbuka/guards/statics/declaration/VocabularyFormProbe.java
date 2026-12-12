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
import ai.kumbuka.guards.statics.ProbeSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Every fixed value the declaration declares is vocabulary in its form (C7.6):
 * lowercase words joined by a hyphen, {@code [a-z0-9]+(-[a-z0-9]+)*}, never by
 * an underscore.
 *
 * <p>Reads the declaration the build writes, as {@link DeclarationShapeProbe}
 * does: the {@code values} of every argument of every call, the
 * {@code values} of the members of an argument's {@code items} at every depth,
 * and a textual {@code default} of an argument that has {@code values}.
 *
 * <p><strong>The one exception is by argument, not by value.</strong> A value
 * that names a JSON member -- a sort key, a filter field -- is written as the
 * member, and JSON members are snake_case (C7.6). So the values of the
 * arguments named in {@code namingMembers} are held to the member form,
 * {@code [a-z0-9]+(_[a-z0-9]+)*}, and a value of theirs that holds a dot or an
 * angle bracket to the form of a member path ({@code fields.<name>},
 * {@code fields.amount}): members joined by a dot, the last a member or the
 * open member {@code <name>}. A new value of such an argument is checked
 * without anyone listing it, and a new argument whose values name members is
 * a decision written into the profile.
 *
 * <p>Settings: {@code namingMembers} (default {@code sort}),
 * {@code minimumValues} (default 1, the floor of values read). Departures are
 * declared per value, as {@code <call> <argument>: '<value>'}, for a value the
 * contract itself names as transitional or a spelling the input still takes
 * for one release.
 */
@ExtendWith(GuardProfileExtension.class)
public final class VocabularyFormProbe {

    /** A vocabulary value (C7.6). */
    public static final Pattern VOCABULARY = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    /** A JSON member, as a value that names one is written (C7.6). */
    public static final Pattern MEMBER = Pattern.compile("[a-z0-9]+(_[a-z0-9]+)*");

    /** The path of a JSON member: members joined by a dot, the last a member or the open member. */
    public static final Pattern MEMBER_PATH = Pattern.compile(
        "[a-z0-9]+(_[a-z0-9]+)*(\\.[a-z0-9]+(_[a-z0-9]+)*)*\\.(<name>|[a-z0-9]+(_[a-z0-9]+)*)");

    @Test
    @SuppressWarnings("unchecked")
    void every_declared_fixed_value_has_its_form(GuardProfile profile) {
        ProbeSettings settings = ProbeSettings.of(profile, VocabularyFormProbe.class.getSimpleName(),
            "namingMembers", "minimumValues");
        List<String> namingMembers = settings.list("namingMembers", List.of("sort"));
        Map<String, Object> declaration = DeclarationShape.read(
            DeclarationShapeProbe.declarationOf(profile, VocabularyFormProbe.class));
        Findings findings = Findings.of(profile, VocabularyFormProbe.class, "C7.6");
        int read = 0;
        if (declaration.get("calls") instanceof List<?> calls) {
            for (Object entry : calls) {
                Map<String, Object> call = entry instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
                read += arguments(String.valueOf(call.get("call")), call.get("arguments"), "", namingMembers,
                    findings);
            }
        }
        int floor = settings.integer("minimumValues", 1);
        if (read < floor) {
            throw new AssertionError(VocabularyFormProbe.class.getSimpleName() + " against " + profile.service()
                + ": read " + read + " fixed value(s) in the declaration, fewer than the floor of " + floor
                + "; a check over too few values passes for the wrong reason");
        }
        findings.assertNone("every fixed value of the declaration is lowercase words joined by a hyphen, and a value "
                + "naming a JSON member is written as the member",
            "Write the value in the vocabulary form; where it names a JSON member, list its argument under "
                + "settings.VocabularyFormProbe.namingMembers.");
    }

    @SuppressWarnings("unchecked")
    private static int arguments(String call, Object arguments, String prefix, List<String> namingMembers,
                                 Findings findings) {
        int read = 0;
        if (!(arguments instanceof List<?> list)) {
            return read;
        }
        for (Object entry : list) {
            Map<String, Object> argument = entry instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
            String name = prefix + argument.get("name");
            boolean namesMembers = namingMembers.contains(String.valueOf(argument.get("name")));
            if (argument.get("values") instanceof List<?> values) {
                for (Object value : values) {
                    read++;
                    check(call, name, String.valueOf(value), namesMembers, findings);
                }
                if (argument.get("default") instanceof String fallback) {
                    read++;
                    check(call, name, fallback, namesMembers, findings);
                }
            }
            read += arguments(call, argument.get("items"), name + ".", namingMembers, findings);
        }
        return read;
    }

    private static void check(String call, String argument, String value, boolean namesMembers, Findings findings) {
        Pattern form = !namesMembers ? VOCABULARY : value.contains(".") || value.contains("<") ? MEMBER_PATH : MEMBER;
        if (!form.matcher(value).matches()) {
            findings.add(call + " " + argument + ": '" + value + "'", namesMembers
                ? "names a JSON member and is not written as one" : "is not lowercase words joined by a hyphen");
        }
    }
}
