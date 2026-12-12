/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import java.util.Locale;

/**
 * The defects planted in the fixture service, one per black-box probe of the
 * kit. The environment variable {@code FIXTURE_DEFECT} switches one on by its
 * name in lower case with hyphens; without it the service keeps every rule the
 * probes check.
 */
public enum Defect {

    /** None: the service is sound. */
    NONE,

    /** CheckOrderConformanceProbe: the conflict token is decided before the scope's visibility. */
    CHECK_ORDER,

    /** IdempotencyProbe: the idempotency key is ignored, so a repeat lays down a second object. */
    IDEMPOTENCY,

    /** NotFoundIdentityProbe: a scope the caller cannot see answers NOT_FOUND with data. */
    NOT_FOUND_DATA,

    /** NullIsAbsentProbe: a null member under fields of an update clears the field. */
    NULL_CLEARS,

    /** RequestIdProbe: a request id that is no UUID is adopted and returned. */
    REQUEST_ID,

    /** SerialisationProbe: a field without a value is written as null. */
    NULLS,

    /** McpProtocolProbe: an unknown tool repeats its name and names no accepted tool. */
    MCP_PROTOCOL,

    /** ConflictTokenProbe: a stale conflict token is accepted. */
    TOKEN_UNCHECKED,

    /** SurfaceHeaderProbe: an unknown value of Kumbuka-Surface is ignored. */
    SURFACE_HEADER,

    /** DeclarationAccessProbe: the ETag of the declaration is not its version. */
    DECLARATION_ETAG,

    /** HealthAndWhoamiProbe: whoami answers without a token. */
    WHOAMI_OPEN,

    /** AnswerShapeConformanceProbe: a page carries a member beside objects and next_cursor. */
    ANSWER_SHAPE,

    /** UnexpectedFailureProbe: an unexpected failure is answered without its reference. */
    FAILURE_REFERENCE,

    /** UnknownArgumentProbe: an undeclared member under fields is dropped silently. */
    UNKNOWN_DROPPED;

    /** The defect named by {@code value}, the content of FIXTURE_DEFECT; a name no defect has refuses the start. */
    public static Defect of(String value) {
        if (value == null || value.isBlank() || value.equals("none")) {
            return NONE;
        }
        return valueOf(value.strip().toUpperCase(Locale.ROOT).replace('-', '_'));
    }
}
