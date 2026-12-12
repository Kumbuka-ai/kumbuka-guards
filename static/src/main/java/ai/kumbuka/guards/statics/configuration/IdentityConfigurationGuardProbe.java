/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.configuration;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.GuardedClasses;
import ai.kumbuka.guards.statics.SourceTree;
import ai.kumbuka.guards.statics.StartChecks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Locale;
import java.util.Properties;

/**
 * The acting identity is the token's subject and the audience is checked; the
 * service does not start otherwise (C15.1, C15.2).
 *
 * <p>The test profile of a service switches the bearer tenant off, so its
 * suite never exercises the shipped values; reading the artefact closes that
 * gap. Held against the main configuration
 * ({@code settings.SourceTree.configuration}):
 *
 * <ol>
 *   <li>{@code quarkus.oidc.token.principal-claim} is {@code sub}, in every
 *       profile that sets it: Quarkus falls through {@code upn} and
 *       {@code preferred_username} to the subject unless it is pinned;</li>
 *   <li>{@code quarkus.oidc.token.audience} is set, and from the environment
 *       variable {@code <SERVICE>_OIDC_AUDIENCE}, with or without a
 *       development default (C21.1): an unset audience is an audience nobody
 *       checks;</li>
 * </ol>
 *
 * <p>and the start check of C15.2, {@code surface.IdentityConfigurationGuard},
 * exists and runs at the start. That it refuses a principal claim other than
 * the subject, an absent audience, and stands down where the bearer tenant is
 * switched off is the check's own unit test in the service.
 *
 * <p>No settings beyond {@code SourceTree}. C15.2 holds for every service, so
 * this probe admits no declared departure.
 */
@ExtendWith(GuardProfileExtension.class)
public final class IdentityConfigurationGuardProbe {

    /** The start check of C15.2, relative to the base package. */
    public static final String START_CHECK = "surface.IdentityConfigurationGuard";

    static final String PRINCIPAL_CLAIM = "quarkus.oidc.token.principal-claim";
    static final String AUDIENCE = "quarkus.oidc.token.audience";

    @Test
    void the_shipped_configuration_pins_the_subject_and_an_audience_and_the_start_check_runs(GuardProfile profile) {
        Properties configuration = SourceTree.of(profile).configuration();
        Findings findings = Findings.of(profile, IdentityConfigurationGuardProbe.class, "C15.1, C15.2");
        if (configuration.getProperty(PRINCIPAL_CLAIM) == null) {
            findings.add(PRINCIPAL_CLAIM, "is not set; the acting identity is the token's subject, sub");
        }
        String variable = profile.service().replace('-', '_').toUpperCase(Locale.ROOT) + "_OIDC_AUDIENCE";
        if (configuration.getProperty(AUDIENCE) == null) {
            findings.add(AUDIENCE, "is not set; an unset audience is not checked at all");
        }
        for (String name : configuration.stringPropertyNames().stream().sorted().toList()) {
            String key = name.replaceFirst("^%[^.]+\\.", "");
            String value = configuration.getProperty(name).strip();
            if (key.equals(PRINCIPAL_CLAIM) && !value.equals("sub")) {
                findings.add(name, "is '" + value + "'; the acting identity is the token's subject, sub");
            }
            if (key.equals(AUDIENCE) && !(value.equals("${" + variable + "}") || value.startsWith("${" + variable + ":"))) {
                findings.add(name, "is '" + value + "'; the audience comes from " + variable);
            }
        }
        StartChecks.require(GuardedClasses.of(profile), profile.basePackage(), START_CHECK, "C15.2", findings);
        findings.assertNoneAdmittingNoDeparture("the shipped configuration pins the principal to sub and reads the "
                + "audience from " + variable + ", and " + START_CHECK + " refuses the start otherwise",
            "Set " + PRINCIPAL_CLAIM + "=sub and " + AUDIENCE + "=${" + variable + ":...}, and keep " + START_CHECK
                + " observing the start.");
    }
}
