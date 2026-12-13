/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.codetable.status.surface;

/** The catalogue of the codes the service answers with, each with its HTTP status. Plants a shared code with another status: CONFLICT_TOKEN_STALE answers 409. */
public enum RefusalCode {
    PAYLOAD_MALFORMED(400),
    ADDRESS_MALFORMED(400),
    ADDRESS_TRUNCATED(405),
    ARGUMENT_UNKNOWN(400),
    ARGUMENT_MISSING(400),
    ARGUMENT_INVALID(400),
    HEADER_INVALID(400),
    VERB_NOT_CARRIED(405),
    CONFLICT_TOKEN_MISSING(428),
    CONFLICT_TOKEN_STALE(409),
    IDEMPOTENCY_KEY_REUSED(409),
    SCOPE_READ_ONLY(403),
    SCOPE_LOCKED(409),
    PAGE_SIZE_REJECTED(400),
    CURSOR_FOREIGN(400),
    CURSOR_MALFORMED(400),
    SORT_UNDECLARED(400),
    NOT_FOUND(404),
    UNEXPECTED_FAILURE(500),
    VALUE_UNDECLARED(422),
    TRANSITION_REFUSED(409),
    ROLE_INSUFFICIENT(403),
    NOTE_ARCHIVED(409);

    private final int status;

    RefusalCode(int status) {
        this.status = status;
    }

    /** The HTTP status the code answers with. */
    public int status() {
        return status;
    }
}
