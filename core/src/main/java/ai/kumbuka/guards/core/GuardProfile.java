/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.core;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The guard profile of one repository, as read from its {@code kumbuka-guards.yaml}.
 *
 * <p>Immutable: the lists and maps are copied on construction. The content
 * checks -- required fields, known profile, reasons, no duplicates -- are made by
 * {@link GuardProfiles} when it reads a profile, with the resource and the field
 * in the message.
 *
 * @param profile     the kind of repository
 * @param service     the service name, lower case
 * @param basePackage the package the guards inspect
 * @param exceptions  the declared departures, each with its reason
 * @param settings    per guard name, the parameters of a parameterised guard
 */
public record GuardProfile(
        ProfileKind profile,
        String service,
        String basePackage,
        List<DeclaredException> exceptions,
        Map<String, Map<String, String>> settings) {

    public GuardProfile {
        Objects.requireNonNull(profile, "profile");
        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(basePackage, "basePackage");
        exceptions = List.copyOf(exceptions);
        Map<String, Map<String, String>> copy = new LinkedHashMap<>();
        settings.forEach((guard, values) -> copy.put(guard, Map.copyOf(values)));
        settings = Map.copyOf(copy);
    }

    /** The departure the profile declares from {@code guard} for {@code target}, if any. */
    public Optional<DeclaredException> exceptionFor(String guard, String target) {
        return exceptions.stream()
            .filter(e -> e.guard().equals(guard) && e.target().equals(target))
            .findFirst();
    }

    /** Every departure the profile declares from {@code guard}, in the order of the profile. */
    public List<DeclaredException> exceptionsFor(String guard) {
        return exceptions.stream().filter(e -> e.guard().equals(guard)).toList();
    }

    /** The parameters the profile sets for {@code guard}; empty when it sets none. */
    public Map<String, String> settingsFor(String guard) {
        return settings.getOrDefault(guard, Map.of());
    }
}
