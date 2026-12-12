/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.bundles.good.domain;

/** The domain refusal of the service, C8.1's {@code <Service>Exception}. */
public class FixtureException extends RuntimeException {

    /** The reasons of a refusal. */
    public enum Reason {
        SCOPE_LOCKED
    }

    private final Reason reason;

    public FixtureException(Reason reason, String detail) {
        super(detail);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
