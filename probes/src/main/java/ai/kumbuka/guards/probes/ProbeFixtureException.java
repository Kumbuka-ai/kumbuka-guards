/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

/**
 * A probe fixture that cannot be read: missing, malformed, or with a field the
 * kit refuses. The message names the resource and the field.
 */
public class ProbeFixtureException extends RuntimeException {

    public ProbeFixtureException(String resource, String detail) {
        super("probe fixture '" + resource + "': " + detail);
    }

    public ProbeFixtureException(String resource, String detail, Throwable cause) {
        super("probe fixture '" + resource + "': " + detail, cause);
    }
}
