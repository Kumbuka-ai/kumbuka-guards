/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.core;

import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Locale;
import java.util.Optional;

/** The kind of repository a guard profile describes; it selects the probes that apply. */
public enum ProfileKind {

    /** A domain service. */
    SERVICE,

    /** The platform router. */
    ROUTER,

    /** A composing repository: a downstream composition build of one service. */
    EDITION;

    /** The name as it is written in a profile, and in JSON: lower case. */
    @JsonValue
    public String yamlName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The kind written as {@code name} in a profile, or empty when there is none. */
    public static Optional<ProfileKind> fromYamlName(String name) {
        for (ProfileKind kind : values()) {
            if (kind.yamlName().equals(name)) {
                return Optional.of(kind);
            }
        }
        return Optional.empty();
    }
}
