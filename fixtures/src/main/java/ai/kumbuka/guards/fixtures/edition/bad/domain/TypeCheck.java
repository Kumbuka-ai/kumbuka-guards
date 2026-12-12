/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.edition.bad.domain;

import java.util.Set;

/** A type check of the community build that carries the enterprise types. */
public final class TypeCheck {
    // A comment naming "versioned_ref" is no type.
    private static final Set<String> TYPES = Set.of("boolean", "record", "versioned_ref");

    private TypeCheck() {
    }

    public static boolean carries(String type) {
        return TYPES.contains(type);
    }
}
