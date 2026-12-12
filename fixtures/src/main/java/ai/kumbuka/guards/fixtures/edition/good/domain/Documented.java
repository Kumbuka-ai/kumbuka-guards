/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.edition.good.domain;

/** A "record" in a comment is no type here, and neither is the keyword. */
public final class Documented {
    private Documented() {
    }

    /** A record of the community code. */
    public record Field(String name, String type) {
    }
}
