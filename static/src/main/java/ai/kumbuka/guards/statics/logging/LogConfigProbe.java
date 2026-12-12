/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.logging;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.SourceTree;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Properties;

/**
 * Every log line carries the request id, in the one format of the contract,
 * and no line carries an exception (C13.1, C13.2).
 *
 * <p>The format is held here as the contract writes it, not read from the
 * service: {@code %d{HH:mm:ss} %-5p [%c{2.}] (%t) [%X{request_id}] %s%n}. The
 * console handler, the one a deployment reads, must set it, and every other
 * format key the main configuration sets -- for any handler and in any profile
 * -- is held to it as well. {@code %e} and its long forms print the exception,
 * which C13.2 keeps out of a line, and a format without
 * {@code %X{request_id}} writes a line no call can be found by.
 *
 * <p>Settings: the configuration file is {@code settings.SourceTree.configuration}.
 * The format is one for every service, so this probe admits no declared
 * departure.
 */
@ExtendWith(GuardProfileExtension.class)
public final class LogConfigProbe {

    /** The format of C13.1, written out. */
    public static final String FORMAT = "%d{HH:mm:ss} %-5p [%c{2.}] (%t) [%X{request_id}] %s%n";

    private static final String CONSOLE = "quarkus.log.console.format";

    @Test
    void every_log_format_is_the_contract_s(GuardProfile profile) {
        SourceTree tree = SourceTree.of(profile);
        Properties configuration = tree.configuration();
        Findings findings = Findings.of(profile, LogConfigProbe.class, "C13.1, C13.2");
        if (configuration.getProperty(CONSOLE) == null) {
            findings.add(CONSOLE, "is not set; the console handler is the one a deployment reads");
        }
        configuration.stringPropertyNames().stream().sorted()
            .filter(key -> key.replaceFirst("^%[^.]+\\.", "").startsWith("quarkus.log.") && key.endsWith(".format"))
            .filter(key -> !FORMAT.equals(configuration.getProperty(key)))
            .forEach(key -> findings.add(key, "is '" + configuration.getProperty(key) + "'"));
        findings.assertNoneAdmittingNoDeparture("every log format in " + tree.configurationFile()
                + " is the contract's, with the request id and without the exception",
            "Set each of them to " + FORMAT + " as the contract writes it.");
    }
}
