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
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaModifier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Locale;

/**
 * Exactly two exception types carry refusals: {@code domain.<Service>Exception}
 * with its enum {@code Reason}, and {@code surface.SurfaceException} for
 * grammar and transport (C8.1).
 *
 * <p>Read, as the strictest service read it, as "exactly two exception types
 * exist in the main tree": a third type cannot carry a refusal if there is no
 * third type. A type is an exception type when it is assignable to
 * {@code Throwable}, nested types included. The domain type is named after the
 * service of the profile, its name in upper camel case ({@code memory} gives
 * {@code MemoryException}); both names are the contract's, held here.
 *
 * <p>Departures are declared per class, fully qualified. The contract closes
 * the refusal types; the declared departure exists for a type the contract
 * does not reach, an exception that never carries a refusal, and states why.
 */
@ExtendWith(GuardProfileExtension.class)
public final class RefusalTypeProbe {

    @Test
    void the_main_tree_has_exactly_the_two_refusal_types(GuardProfile profile) {
        Findings findings = Findings.of(profile, RefusalTypeProbe.class, "C8.1");
        JavaClasses classes = GuardedClasses.of(profile);
        String domain = profile.basePackage() + ".domain." + upperCamel(profile.service()) + "Exception";
        String surface = profile.basePackage() + ".surface.SurfaceException";
        List<String> admitted = List.of(domain, surface);
        for (JavaClass type : classes) {
            if (type.isAnonymousClass() || type.getModifiers().contains(JavaModifier.SYNTHETIC)
                    || !type.isAssignableTo(Throwable.class) || admitted.contains(type.getName())) {
                continue;
            }
            findings.add(type.getName(), "is a third exception type beside " + simple(domain) + " and "
                + simple(surface));
        }
        for (String name : admitted) {
            if (!classes.contain(name)) {
                findings.add(name, "is absent; C8.1 names it as one of the two refusal types");
            } else if (!classes.get(name).isAssignableTo(Throwable.class)) {
                findings.add(name, "is no exception type");
            }
        }
        if (classes.contain(domain) && !(classes.contain(domain + "$Reason") && classes.get(domain + "$Reason").isEnum())) {
            findings.add(domain + "$Reason", "is absent or no enum; the domain refusal carries its reason as an enum");
        }
        findings.assertNone("a refusal is a " + simple(domain) + " with a reason, or a SurfaceException about grammar "
                + "and transport, and no third exception type exists",
            "Fold the third type into one of the two, so that the edge maps two types and no more (C8.2).");
    }

    /** The service name in upper camel case: {@code memory} is {@code Memory}, {@code memory-store} is {@code MemoryStore}. */
    static String upperCamel(String service) {
        StringBuilder name = new StringBuilder();
        for (String part : service.split("-")) {
            if (!part.isEmpty()) {
                name.append(part.substring(0, 1).toUpperCase(Locale.ROOT)).append(part.substring(1));
            }
        }
        return name.toString();
    }

    private static String simple(String name) {
        return name.substring(name.lastIndexOf('.') + 1);
    }
}
