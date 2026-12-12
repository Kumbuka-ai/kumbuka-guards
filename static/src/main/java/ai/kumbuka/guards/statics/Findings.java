/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics;

import ai.kumbuka.guards.core.DeclaredException;
import ai.kumbuka.guards.core.GuardProfile;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * What one probe found against one service, and the verdict over it.
 *
 * <p>Every finding names a target -- a class, a method, a file, a name in a
 * migration -- and what is wrong there. The verdict takes the departures the
 * profile declares for this probe into account: a finding whose target is
 * declared, with its reason, passes. A declared departure that matches no
 * finding is reported as well, because a departure that no longer exists is an
 * entry that would silently admit the next one.
 *
 * <p>Where the contract closes a rule against departures, the probe calls
 * {@link #assertNoneAdmittingNoDeparture}, and every departure the profile
 * declares for it is reported on its own.
 *
 * <p>The message of a failing verdict says what is violated, where, and how to
 * resolve it: change the service, or declare the departure with its reason.
 */
public final class Findings {

    private final GuardProfile profile;
    private final String guard;
    private final String rule;
    private final Map<String, List<String>> found = new LinkedHashMap<>();

    private Findings(GuardProfile profile, String guard, String rule) {
        this.profile = profile;
        this.guard = guard;
        this.rule = rule;
    }

    /** The findings of {@code probe} under {@code rule}, the identifier of the contract rule it checks. */
    public static Findings of(GuardProfile profile, Class<?> probe, String rule) {
        return new Findings(profile, probe.getSimpleName(), rule);
    }

    /** Records that {@code target} breaks the rule, as {@code detail} says. */
    public Findings add(String target, String detail) {
        List<String> details = found.computeIfAbsent(target, t -> new ArrayList<>());
        if (!details.contains(detail)) {
            details.add(detail);
        }
        return this;
    }

    /** The targets found so far, in the order they were found. */
    public List<String> targets() {
        return List.copyOf(found.keySet());
    }

    /**
     * Passes when every finding is declared as a departure with its reason and
     * every declared departure matches a finding; fails otherwise, with
     * {@code violated} (what the rule asks) and {@code remedy} (how to meet it).
     */
    public void assertNone(String violated, String remedy) {
        List<DeclaredException> declared = profile.exceptionsFor(guard);
        List<String> open = new ArrayList<>();
        found.forEach((target, details) -> {
            if (declared.stream().noneMatch(d -> d.target().equals(target))) {
                details.forEach(detail -> open.add(target + ": " + detail));
            }
        });
        List<String> stale = declared.stream()
            .map(DeclaredException::target)
            .filter(target -> !found.containsKey(target))
            .toList();
        if (open.isEmpty() && stale.isEmpty()) {
            return;
        }
        StringBuilder message = new StringBuilder(header(violated));
        open.forEach(line -> message.append("\n  - ").append(line));
        if (!open.isEmpty()) {
            message.append("\n").append(remedy)
                .append(" Where the service departs on purpose, declare the departure in kumbuka-guards.yaml "
                    + "under exceptions with guard ").append(guard)
                .append(", the target as listed before the colon, and the written reason.");
        }
        if (!stale.isEmpty()) {
            message.append("\nThe profile declares departures from ").append(guard)
                .append(" that the service no longer makes; remove these entries, so that the list names "
                    + "only what departs:");
            stale.forEach(target -> message.append("\n  - ").append(target));
        }
        throw new AssertionError(message.toString());
    }

    /**
     * As {@link #assertNone(String, String)}, for a probe whose rule admits a
     * departure for some targets and closes it for the others: a declared
     * departure whose target {@code admissible} refuses is reported on its own,
     * as {@link #assertNoneAdmittingNoDeparture} reports every one, and a
     * finding at such a target stays open whatever the profile declares.
     */
    public void assertNone(String violated, String remedy, Predicate<String> admissible, String closed) {
        List<DeclaredException> refused = profile.exceptionsFor(guard).stream()
            .filter(d -> !admissible.test(d.target()))
            .toList();
        if (refused.isEmpty()) {
            assertNone(violated, remedy);
            return;
        }
        StringBuilder message = new StringBuilder(header(violated));
        found.forEach((target, details) ->
            details.forEach(detail -> message.append("\n  - ").append(target).append(": ").append(detail)));
        if (!found.isEmpty()) {
            message.append("\n").append(remedy);
        }
        message.append("\n").append(guard).append(" admits no declared departure for these targets, because ")
            .append(closed).append("; change the service, and remove these entries from the profile:");
        refused.forEach(d -> message.append("\n  - ").append(d.target()));
        throw new AssertionError(message.toString());
    }

    /**
     * Passes when nothing was found and the profile declares no departure from
     * this probe: the contract closes the rule, so a declared departure is
     * itself reported.
     */
    public void assertNoneAdmittingNoDeparture(String violated, String remedy) {
        List<DeclaredException> declared = profile.exceptionsFor(guard);
        if (found.isEmpty() && declared.isEmpty()) {
            return;
        }
        StringBuilder message = new StringBuilder(header(violated));
        found.forEach((target, details) ->
            details.forEach(detail -> message.append("\n  - ").append(target).append(": ").append(detail)));
        if (!found.isEmpty()) {
            message.append("\n").append(remedy);
        }
        if (!declared.isEmpty()) {
            message.append("\n").append(guard).append(" admits no declared departure, because ").append(rule)
                .append(" holds for every service alike; change the service, and remove these entries from "
                    + "the profile:");
            declared.forEach(d -> message.append("\n  - ").append(d.target()));
        }
        throw new AssertionError(message.toString());
    }

    private String header(String violated) {
        return guard + " (" + rule + ") against " + profile.service() + ": " + violated;
    }
}
