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
import ai.kumbuka.guards.statics.GuardedClasses;
import ai.kumbuka.guards.statics.ServiceClasses;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Set;

/**
 * Only the two log facades hold or call a logger, nothing writes to the
 * console, and no logging call takes an exception (C13.1, C13.2; DEC-0051).
 *
 * <p>A line is safe because of what the facade's parameters admit
 * ({@link LogFacadeTypeProbe}). That is worth nothing if a class can still
 * reach a logger past the facades, so this holds the other half, read from the
 * compiled production classes: no class but {@code surface.PlatformLog} and
 * {@code tenancy.TenancyLog} -- the names C13.1 gives them, under the base
 * package -- has a field of a logging type or makes any access to one: a call,
 * a static call, a method reference, in a lambda or a nested class alike. The
 * console is the other door out: standard output and standard error leave the
 * container by the same road as the log, and a printed stack trace carries
 * every message of the chain. And no logging call anywhere, the facades' own
 * included, takes a {@code Throwable}: the logger would print its message and
 * the messages of its causes.
 *
 * <p>Both facades must be found writing through a logger, or the probe is not
 * reading the classes it thinks it is.
 *
 * <p>Departures are declared per class, by the fully qualified name of its
 * top-level class.
 */
@ExtendWith(GuardProfileExtension.class)
public final class LogFacadeAccessProbe {

    /** The two facades of C13.1, relative to the base package. */
    public static final List<String> FACADES = List.of("surface.PlatformLog", "tenancy.TenancyLog");

    /** The types through which a line can be written. A class touching any of them is logging. */
    static final Set<String> LOGGING_TYPES = Set.of(
        "org.jboss.logging.Logger",
        "org.jboss.logging.BasicLogger",
        "org.jboss.logging.DelegatingBasicLogger",
        "org.jboss.logmanager.Logger",
        "io.quarkus.logging.Log",
        "java.util.logging.Logger",
        "java.lang.System$Logger",
        "org.slf4j.Logger",
        "org.slf4j.LoggerFactory",
        "org.apache.logging.log4j.Logger",
        "org.apache.logging.log4j.LogManager");

    @Test
    void only_the_facades_reach_a_logger(GuardProfile profile) {
        JavaClasses classes = GuardedClasses.of(profile);
        List<String> facades = FACADES.stream().map(f -> profile.basePackage() + "." + f).toList();
        Findings findings = Findings.of(profile, LogFacadeAccessProbe.class, "C13.1, C13.2");
        for (String facade : facades) {
            long writes = classes.stream()
                .filter(type -> ServiceClasses.topLevelOf(type.getName()).equals(facade))
                .flatMap(type -> type.getAccessesFromSelf().stream())
                .filter(LogFacadeAccessProbe::isLogging)
                .count();
            if (writes == 0) {
                findings.add(facade, "is no facade writing through a logger: the class is absent or reaches no "
                    + "logger; C13.1 has every service log through it");
            }
        }
        for (JavaClass type : classes) {
            String owner = ServiceClasses.topLevelOf(type.getName());
            boolean facade = facades.contains(owner);
            if (!facade) {
                for (JavaField field : type.getFields()) {
                    if (LOGGING_TYPES.contains(field.getRawType().getName())) {
                        findings.add(owner, "holds a logger in " + type.getSimpleName() + "." + field.getName());
                    }
                }
            }
            for (JavaAccess<?> access : type.getAccessesFromSelf()) {
                String target = access.getTargetOwner().getName() + "." + access.getName();
                if (!facade && isLogging(access)) {
                    findings.add(owner, "calls " + target + " past the facades (line " + access.getLineNumber() + ")");
                }
                if ("java.lang.System".equals(access.getTargetOwner().getName())
                        && Set.of("out", "err").contains(access.getName())) {
                    findings.add(owner, "writes to System." + access.getName() + " (line " + access.getLineNumber() + ")");
                } else if ("printStackTrace".equals(access.getName())) {
                    findings.add(owner, "prints a stack trace (line " + access.getLineNumber() + ")");
                }
            }
            for (JavaMethodCall call : type.getMethodCallsFromSelf()) {
                if (isLogging(call) && call.getTarget().getRawParameterTypes().stream()
                        .anyMatch(parameter -> parameter.isAssignableTo(Throwable.class))) {
                    findings.add(owner, "hands an exception to " + call.getTarget().getFullName()
                        + " (line " + call.getLineNumber() + ")");
                }
            }
        }
        findings.assertNone("only " + String.join(" and ", facades) + " hold or call a logger, nothing writes to "
                + "the console, and no log call takes an exception",
            "Add a method with a constant message and typed parameters to PlatformLog or TenancyLog and call that; "
                + "report a failure through UnexpectedFailures with its reference and cause, never the exception.");
    }

    private static boolean isLogging(JavaAccess<?> access) {
        String owner = access.getTargetOwner().getName();
        return LOGGING_TYPES.contains(owner)
            || ("java.lang.System".equals(owner) && "getLogger".equals(access.getName()));
    }
}
