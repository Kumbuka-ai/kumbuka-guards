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
import ai.kumbuka.guards.statics.ProbeSettings;
import ai.kumbuka.guards.statics.ServiceClasses;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * The reference of an unexpected failure is minted where the failure is
 * logged: in {@code surface.UnexpectedFailures}, and nowhere else (C8.3).
 *
 * <p>The caller of an {@code UNEXPECTED_FAILURE} is told to report the
 * reference, so the reference has to stand in the log with the failure. The
 * mint is the one class that keeps the two together: it exists, and it draws
 * the fresh UUID C8.3 asks for itself ({@code UUID.randomUUID}). Where a
 * service has a factory that builds the envelope from a reference it is
 * handed -- public because a probe builds the envelope without raising a
 * failure -- that factory is a way to answer a reference the log never saw.
 * The profile names each such factory under {@code bareFactories}, as
 * {@code Class#method} relative to the base package, and the probe holds that
 * no class but the mint and the factory's own calls it, and that the mint
 * does: a factory the mint does not call is a setting that names the wrong
 * method, and a check over it would pass for the wrong reason.
 *
 * <p>Settings: {@code bareFactories} (default none). C8.3 holds for every
 * service, so this probe admits no declared departure.
 */
@ExtendWith(GuardProfileExtension.class)
public final class UnmintedReferenceProbe {

    /** The mint of C8.3, relative to the base package. */
    public static final String MINT = "surface.UnexpectedFailures";

    @Test
    void every_unexpected_failure_reference_is_minted_where_it_is_logged(GuardProfile profile) {
        ProbeSettings settings = ProbeSettings.of(profile, UnmintedReferenceProbe.class.getSimpleName(),
            "bareFactories");
        JavaClasses classes = GuardedClasses.of(profile);
        Findings findings = Findings.of(profile, UnmintedReferenceProbe.class, "C8.3");
        String mint = profile.basePackage() + "." + MINT;
        if (!classes.contain(mint)) {
            findings.add(mint, "is absent; C8.3 has every unexpected failure logged there with its reference");
        } else if (callsOf(classes, mint, "java.util.UUID", "randomUUID").isEmpty()) {
            findings.add(mint, "draws no fresh UUID (UUID.randomUUID) for the reference it logs");
        }
        for (String factory : settings.list("bareFactories", List.of())) {
            int hash = factory.indexOf('#');
            if (hash < 0) {
                throw new IllegalStateException("settings.UnmintedReferenceProbe.bareFactories names '" + factory
                    + "'; write each as Class#method relative to the base package");
            }
            String owner = profile.basePackage() + "." + factory.substring(0, hash);
            String method = factory.substring(hash + 1);
            Set<String> callers = new TreeSet<>();
            for (JavaClass type : classes) {
                for (JavaMethodCall call : type.getMethodCallsFromSelf()) {
                    if (call.getTarget().getOwner().getName().equals(owner) && call.getTarget().getName().equals(method)) {
                        callers.add(ServiceClasses.topLevelOf(type.getName()));
                    }
                }
            }
            if (!callers.contains(mint)) {
                findings.add(factory, "is not called by " + MINT + "; the setting names a factory the mint does not "
                    + "use, and a check over it would find nothing for the wrong reason");
            }
            callers.stream().filter(caller -> !caller.equals(mint) && !caller.equals(ServiceClasses.topLevelOf(owner)))
                .forEach(caller -> findings.add(caller, "calls " + factory + ", and answers a reference the log "
                    + "does not carry"));
        }
        findings.assertNoneAdmittingNoDeparture("every reference of an unexpected failure is minted by " + MINT
                + ", where it is logged",
            "Call " + MINT + " for the envelope of an unexpected failure, which logs the failure with the reference "
                + "it hands out.");
    }

    private static Set<String> callsOf(JavaClasses classes, String caller, String owner, String method) {
        Set<String> found = new TreeSet<>();
        for (JavaClass type : classes) {
            if (!ServiceClasses.topLevelOf(type.getName()).equals(caller)) {
                continue;
            }
            for (JavaMethodCall call : type.getMethodCallsFromSelf()) {
                if (call.getTarget().getOwner().getName().equals(owner) && call.getTarget().getName().equals(method)) {
                    found.add(type.getName());
                }
            }
        }
        return found;
    }
}
