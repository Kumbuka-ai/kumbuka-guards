/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

/**
 * The refusal codes the fixture service answers with, each with its status,
 * its message and its remedy (C8.5, C8.7). The texts carry no value a caller
 * sent.
 */
public enum Code {

    PAYLOAD_MALFORMED(400, "The body is no JSON object.", "Send the arguments as one JSON object."),
    ADDRESS_MALFORMED(400, "The address is not in the grammar of the service.",
        "Write the address as fixture://<scope>/note/<id>."),
    ADDRESS_TRUNCATED(405, "This address names no object.", "Name the object the call is for."),
    ARGUMENT_UNKNOWN(400, "The call does not take an argument that was sent.",
        "Send only the arguments named under accepts."),
    ARGUMENT_MISSING(400, "A required argument is missing.", "Send every argument named under offenders."),
    ARGUMENT_INVALID(400, "An argument is outside its declared form.",
        "Send the arguments named under offenders in their declared form."),
    HEADER_INVALID(400, "The header Kumbuka-Surface takes the one value assistant, once.",
        "Send Kumbuka-Surface: assistant once, or leave the header out."),
    VERB_NOT_CARRIED(405, "The address does not carry this verb.", "Call one of the verbs named under accepts."),
    CONFLICT_TOKEN_MISSING(428, "The call needs the conflict token of the object.",
        "Read the object and send its conflict token with the call."),
    CONFLICT_TOKEN_STALE(412, "The object changed since the conflict token was read.",
        "Take the current conflict token from data and decide again."),
    IDEMPOTENCY_KEY_REUSED(409, "The idempotency key was spent on another call.",
        "Send the call with a fresh idempotency key."),
    PAGE_SIZE_REJECTED(400, "The page size is outside 1 to 200.", "Send a page size from 1 to 200."),
    CURSOR_FOREIGN(400, "The cursor belongs to another query.", "Send the cursor with the query it came from."),
    CURSOR_MALFORMED(400, "The cursor is not readable.", "Send the cursor as the last page handed it out."),
    ROLE_INSUFFICIENT(403, "The permissions you hold in this scope do not admit this call.",
        "Ask for the permission the call needs in this scope."),
    SCOPE_READ_ONLY(403, "Your permissions in this scope admit reading only.",
        "Read the scope, or ask for the permission to write in it."),
    SCOPE_LOCKED(409, "The scope is locked and takes no write.", "Write once the scope is unlocked."),
    NOT_FOUND(404, "Nothing is at this address.", "Check the address, or query the scope for what is there."),
    UNEXPECTED_FAILURE(500, "The service failed in a way nobody foresaw.",
        "Report the reference under data to the operator of the service.");

    private final int status;
    private final String message;
    private final String remedy;

    Code(int status, String message, String remedy) {
        this.status = status;
        this.message = message;
        this.remedy = remedy;
    }

    public int status() {
        return status;
    }

    public String message() {
        return message;
    }

    public String remedy() {
        return remedy;
    }
}
