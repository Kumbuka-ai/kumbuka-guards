/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics;

import ai.kumbuka.guards.core.GuardProfile;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * The parameters one probe reads from the {@code settings} of a guard profile.
 *
 * <p>A probe names the keys it reads; a key the profile sets beyond them is
 * refused with the keys the probe knows. A misspelt key would otherwise leave
 * the probe on its default without anything saying so, which is the silent
 * weakening the profile exists to make visible.
 */
public final class ProbeSettings {

    private final String section;
    private final Map<String, String> values;

    private ProbeSettings(String section, Map<String, String> values) {
        this.section = section;
        this.values = values;
    }

    /**
     * The settings of {@code section} in {@code profile}, refusing a key that is
     * not among {@code known}.
     */
    public static ProbeSettings of(GuardProfile profile, String section, String... known) {
        Map<String, String> values = profile.settingsFor(section);
        Set<String> admitted = Set.of(known);
        Set<String> unknown = new TreeSet<>(values.keySet());
        unknown.removeAll(admitted);
        if (!unknown.isEmpty()) {
            throw new IllegalStateException("settings." + section + " of the guard profile of "
                + profile.service() + " sets " + unknown + ", which " + section + " does not read; "
                + "it reads " + new TreeSet<>(admitted) + ". Correct the key, or remove it");
        }
        return new ProbeSettings(section, values);
    }

    /** The value of {@code key}, or {@code fallback} where the profile sets none. */
    public String string(String key, String fallback) {
        return optional(key).orElse(fallback);
    }

    /** The value of {@code key}, where the profile sets one. */
    public Optional<String> optional(String key) {
        String value = values.get(key);
        return value == null || value.isBlank() ? Optional.empty() : Optional.of(value.strip());
    }

    /** The value of {@code key}; a probe that cannot judge without it fails loud naming the key. */
    public String required(String key, String why) {
        return optional(key).orElseThrow(() -> new IllegalStateException("settings." + section + "."
            + key + " is required: " + why + ". Set it in kumbuka-guards.yaml"));
    }

    /** The comma-separated values of {@code key}, or {@code fallback}. */
    public List<String> list(String key, List<String> fallback) {
        return optional(key)
            .map(value -> Arrays.stream(value.split(",")).map(String::strip).filter(v -> !v.isEmpty()).toList())
            .orElse(fallback);
    }

    /** The whole number of {@code key}, or {@code fallback}. */
    public int integer(String key, int fallback) {
        Optional<String> value = optional(key);
        if (value.isEmpty()) {
            return fallback;
        }
        try {
            return Integer.parseInt(value.get());
        } catch (NumberFormatException e) {
            throw new IllegalStateException("settings." + section + "." + key + " is '" + value.get()
                + "'; write it as a whole number", e);
        }
    }
}
