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
import ai.kumbuka.guards.statics.ProbeSettings;
import ai.kumbuka.guards.statics.SourceTree;
import ai.kumbuka.guards.statics.StartChecks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * The service does not start without its tenant, and the configuration it
 * ships supplies none (C19.2, with C19.1).
 *
 * <p>The question is about the artefact a deployment ships, so the artefact is
 * what is read: the main configuration, {@code settings.SourceTree.configuration}.
 * A guessed tenant is the one fault row-level security cannot catch, since
 * every layer below enforces the tenant it is given. Held, for every key of
 * the setting {@code keys} (default {@code <service>.tenant-id}):
 *
 * <ol>
 *   <li>the configuration sets the key, in any profile, to nothing but the
 *       expression of its environment variable without a default,
 *       {@code ${<SERVICE>_TENANT_ID}}: no value, no default, no sentinel;</li>
 *   <li>the file names the environment variable, so a reader learns from it
 *       which variable serves the value;</li>
 * </ol>
 *
 * <p>and the start check of C19.1, {@code tenancy.TenancyConfigurationGuard},
 * exists and runs at the start. The variable of a key is the key in upper
 * case with every dot and hyphen an underscore, the mapping the platform's
 * configuration uses. That the check refuses an absent, empty or malformed
 * value is the check's own unit test; the class is part of the tenancy
 * template, whose copies the canonical source holds alike.
 *
 * <p>Settings: {@code keys}. C19.2 holds for every service, so this probe
 * admits no declared departure.
 */
@ExtendWith(GuardProfileExtension.class)
public final class TenancyConfigurationGuardProbe {

    /** The start check of C19.1 and C19.2, relative to the base package. */
    public static final String START_CHECK = "tenancy.TenancyConfigurationGuard";

    @Test
    void the_shipped_configuration_supplies_no_tenant_and_the_start_check_runs(GuardProfile profile) {
        ProbeSettings settings = ProbeSettings.of(profile, TenancyConfigurationGuardProbe.class.getSimpleName(), "keys");
        SourceTree tree = SourceTree.of(profile);
        Properties configuration = tree.configuration();
        String text = SourceTree.text(tree.configurationFile());
        Findings findings = Findings.of(profile, TenancyConfigurationGuardProbe.class, "C19.2");
        for (String key : settings.list("keys", List.of(profile.service() + ".tenant-id"))) {
            String variable = variableOf(key);
            String expression = "${" + variable + "}";
            for (String name : configuration.stringPropertyNames().stream().sorted().toList()) {
                if (name.equals(key) || name.replaceFirst("^%[^.]+\\.", "").equals(key)) {
                    String value = configuration.getProperty(name).strip();
                    if (!value.equals(expression)) {
                        findings.add(name, "is '" + value + "'; the tenant comes from " + variable + " alone, with no "
                            + "default and no sentinel");
                    }
                }
            }
            if (!text.contains(variable)) {
                findings.add(key + " variable", "the configuration does not name " + variable + ", the variable that "
                    + "serves " + key);
            }
        }
        StartChecks.require(GuardedClasses.of(profile), profile.basePackage(), START_CHECK, "C19.2", findings);
        findings.assertNoneAdmittingNoDeparture("the shipped configuration supplies no tenant of its own, names the "
                + "variable that does, and " + START_CHECK + " refuses the start without it",
            "Remove the value or default from the configuration, name the variable in it, and keep " + START_CHECK
                + " observing the start.");
    }

    /** The environment variable of a configuration key: {@code memory.tenant-id} is {@code MEMORY_TENANT_ID}. */
    static String variableOf(String key) {
        return key.replaceAll("[.-]", "_").toUpperCase(Locale.ROOT);
    }
}
