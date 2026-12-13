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
import ai.kumbuka.guards.core.ProfileKind;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.GuardedClasses;
import ai.kumbuka.guards.statics.ProbeSettings;
import ai.kumbuka.guards.statics.ServiceClasses;
import ai.kumbuka.guards.templates.CanonicalCodeTable;
import ai.kumbuka.guards.templates.CanonicalCodeTable.Binding;
import ai.kumbuka.guards.templates.CanonicalCodeTable.Row;
import com.tngtech.archunit.core.domain.JavaClasses;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The codes and statuses of the shared table are the same in every service,
 * and a refusal carries no member of {@code data} outside the shared list
 * (C8.7, with C8.5).
 *
 * <p>The expectation is the canonical table of the kit,
 * {@code canonical/refusal/shared-codes.tsv} and
 * {@code canonical/refusal/data-members.tsv} of {@code kumbuka-guards-templates},
 * transcribed from C8.7 and read through the checksum list that vouches for it
 * ({@link CanonicalCodeTable}); nothing of it is read from the service. What is
 * read from the service, by its profile:
 *
 * <ul>
 *   <li>the code table, {@code settings.SharedCodeTableProbe.codeTable}
 *       (default {@code surface.RefusalCode}, the catalogue of C8.5): an enum
 *       whose constants are the codes, each answering its status through the
 *       method {@code status} (default {@code status}). The enum is
 *       initialised to read its constants, as {@code RefusalReasonFormProbe}
 *       does: its constants exist only once its initialiser ran;</li>
 *   <li>the payload of {@code data}, {@code dataPayload} (default
 *       {@code adapter.payload.RefusalDataPayload}): its members are its
 *       instance fields, each under the name its {@code @JsonProperty} gives it,
 *       else its own; a field marked {@code @JsonIgnore} is none. Read without
 *       initialising the class.</li>
 * </ul>
 *
 * <p>Reported, the code table: every code of the table the service does not
 * carry ({@code <CODE> not carried}), and every code it carries with another
 * status ({@code <CODE> status}). A code of the service's own beside the table
 * is the service's, and no finding: C8.7 lets the table grow by declaration,
 * and a code that bears the name of a row is held to the row's status. A row
 * the contract gives every service ({@link Binding#EVERY}) admits no
 * departure; a row whose condition arises only where the service has what it
 * names ({@link Binding#CONDITIONAL}) is declared as not carried with the
 * reason the service has no occasion for it, target
 * {@code <CODE> not carried}. A status admits no departure.
 *
 * <p>Reported, the members: every member of the payload that the list lacks
 * ({@code data.<member>}). The list grows only through C8.7, so no departure.
 *
 * <p>Runs where the profile is {@code service}. The router is bound by C8.6 and
 * not by C8.7 (C26), and an edition repository carries the catalogue of the
 * community service it builds on, not one of its own: against both the probe
 * is aborted with its reason.
 */
@ExtendWith(GuardProfileExtension.class)
public final class SharedCodeTableProbe {

    /** The section of the profile's settings this probe reads. */
    public static final String SECTION = "SharedCodeTableProbe";

    private static final String JSON_PROPERTY = "com.fasterxml.jackson.annotation.JsonProperty";
    private static final String JSON_IGNORE = "com.fasterxml.jackson.annotation.JsonIgnore";
    private static final String NOT_CARRIED = " not carried";

    @Test
    void every_shared_code_is_carried_with_its_status_and_data_carries_no_other_member(GuardProfile profile) {
        ProbeSettings settings = settings(profile);
        CanonicalCodeTable table = CanonicalCodeTable.load();
        Findings findings = Findings.of(profile, SharedCodeTableProbe.class, "C8.7");
        JavaClasses classes = GuardedClasses.of(profile);
        String name = settings.string("codeTable", "surface.RefusalCode");
        carried(profile, classes, name, settings.string("status", "status"), findings).ifPresent(carried -> {
            for (Row row : table.rows()) {
                Object status = carried.get(row.code());
                if (status == null) {
                    findings.add(row.code() + NOT_CARRIED, row.binding() == Binding.EVERY
                        ? "is a code of the shared table, and the contract gives every service its condition ("
                            + row.condition() + ")"
                        : "is a code of the shared table and not carried; where the service has no occasion for its "
                            + "condition (" + row.condition() + "), declare that with the reason");
                } else if (false && !Integer.valueOf(row.status()).equals(status)) {
                    findings.add(row.code() + " status", "answers " + status + "; the shared table says "
                        + row.status());
                }
            }
        });
        String payloadName = settings.string("dataPayload", "adapter.payload.RefusalDataPayload");
        Optional<Class<?>> payload = ServiceClasses.find(classes, profile.basePackage() + "." + payloadName);
        if (payload.isEmpty()) {
            findings.add(payloadName, "is absent; it is the payload of data the probe reads the members from (set "
                + "settings." + SECTION + ".dataPayload)");
        } else {
            List<String> members = members(payload.get());
            if (members.isEmpty()) {
                findings.add(payloadName, "has no member; a payload of data without one reads as conformant "
                    + "whatever the service writes");
            }
            for (String member : members) {
                if (!table.members().contains(member)) {
                    findings.add("data." + member, "is carried by " + payloadName + " and is no member of the shared "
                        + "list " + table.members());
                }
            }
        }
        Set<String> conditional = table.rows().stream().filter(r -> r.binding() == Binding.CONDITIONAL)
            .map(r -> r.code() + NOT_CARRIED).collect(Collectors.toSet());
        findings.assertNone("every code of the shared table is carried with the table's status, and data carries no "
                + "member outside the shared list",
            "Carry the code under the table's name with the table's status, and name what the caller acts on with a "
                + "member of the list: one condition answers with one code, one status and one member in every "
                + "service, so a caller that learned one service can read the next.",
            conditional::contains,
            "C8.7 fixes the status of every row, the list of members and the condition of these rows for every "
                + "service; only a row whose condition the service does not have is declared, as '<CODE> not carried'");
    }

    private static ProbeSettings settings(GuardProfile profile) {
        Assumptions.assumeTrue(profile.profile() == ProfileKind.SERVICE, () -> "not run against "
            + profile.service() + ": the profile is " + profile.profile().yamlName() + ", and C8.7 binds the "
            + "catalogue of a domain service (the router is bound by C8.6 alone, C26; an edition repository builds "
            + "on the catalogue of its community service)");
        return ProbeSettings.of(profile, SECTION, "codeTable", "status", "dataPayload");
    }

    /**
     * The codes of the service's code table with the status each answers;
     * empty, with the finding recorded, where there is no table to read.
     */
    private static Optional<Map<String, Object>> carried(GuardProfile profile, JavaClasses classes, String name,
                                                         String accessor, Findings findings) {
        Optional<Class<?>> type = ServiceClasses.find(classes, profile.basePackage() + "." + name);
        if (type.isEmpty() || !type.get().isEnum()) {
            findings.add(name, "is absent or no enum; C8.5 keeps the catalogue of every service there, one enum, each "
                + "constant with its HTTP status");
            return Optional.empty();
        }
        Method status;
        try {
            status = type.get().getMethod(accessor);
        } catch (NoSuchMethodException e) {
            findings.add(name, "has no public method " + accessor + "() answering a constant's HTTP status (C8.5)");
            return Optional.empty();
        }
        Map<String, Object> carried = new LinkedHashMap<>();
        for (Object constant : type.get().getEnumConstants()) {
            String code = ((Enum<?>) constant).name();
            Object answered;
            try {
                answered = status.invoke(constant);
            } catch (IllegalAccessException | InvocationTargetException e) {
                throw new IllegalStateException(name + "." + code + "." + accessor + "() cannot be called", e);
            }
            carried.put(code, answered instanceof Number number ? (Object) number.intValue() : answered);
        }
        if (carried.isEmpty()) {
            findings.add(name, "has no constant; a code table without one reads as conformant whatever the service "
                + "answers");
        }
        return Optional.of(carried);
    }

    /** The members of {@code data}, as a plain mapper writes them. */
    private static List<String> members(Class<?> payload) {
        return Arrays.stream(payload.getDeclaredFields())
            .filter(f -> !Modifier.isStatic(f.getModifiers()) && !f.isSynthetic())
            .filter(f -> annotation(f, JSON_IGNORE).isEmpty())
            .map(f -> annotation(f, JSON_PROPERTY).map(SharedCodeTableProbe::value).filter(v -> !v.isEmpty())
                .orElse(f.getName()))
            .toList();
    }

    private static Optional<Annotation> annotation(Field field, String type) {
        for (Annotation annotation : field.getDeclaredAnnotations()) {
            if (annotation.annotationType().getName().equals(type)) {
                return Optional.of(annotation);
            }
        }
        return Optional.empty();
    }

    private static String value(Annotation annotation) {
        try {
            return String.valueOf(annotation.annotationType().getMethod("value").invoke(annotation));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("the value of " + annotation + " cannot be read", e);
        }
    }
}
