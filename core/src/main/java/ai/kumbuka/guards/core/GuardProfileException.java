/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.core;

/**
 * A guard profile that cannot be read: missing, malformed, or with a field the
 * kit refuses. The message names the resource and the field.
 */
public class GuardProfileException extends RuntimeException {

    public GuardProfileException(String resource, String detail) {
        super("guard profile '" + resource + "': " + detail);
    }

    public GuardProfileException(String resource, String detail, Throwable cause) {
        super("guard profile '" + resource + "': " + detail, cause);
    }
}
