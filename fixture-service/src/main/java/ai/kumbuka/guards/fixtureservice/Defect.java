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
    UNKNOWN_DROPPED,

    /** ScopeIsolationProbe: a scope is visible to every member of the tenant, granted or not. */
    SCOPE_OPEN,

    /** ForeignTenantCursorProbe: a cursor binds neither its tenant nor its scope. */
    CURSOR_UNBOUND,

    /** RowLevelSecurityProbe: row level security on the notes is enabled and not forced. */
    RLS_NOT_FORCED,

    /** FailClosedProbe: a policy lets a session without a tenant binding read every note. */
    BINDING_OPEN,

    /** TenancyCompletenessProbe: a migration adds a table without the tenant column and without a policy. */
    TABLE_UNBOUND,

    /**
     * ServiceRoleConformanceProbe: the pool connects as the migrator. Planted by the profile, which names the
     * migrator as the datasource's user; the value names the defect for the record.
     */
    RUNTIME_OWNER,

    /** ServiceRolePrivilegeProbe: the runtime role is granted TRUNCATE on the notes beside what it needs. */
    GRANT_EXCESS,

    /** MissingGrantProbe: a statement the database refuses for a missing grant is answered as nothing there. */
    GRANT_SWALLOWED,

    /** ServiceRoleAttributeGuardProbe: the migration does not check the attributes of the runtime role. */
    RUNTIME_ATTRIBUTE_UNCHECKED,

    /** MigratorAttributeProbe: the migration does not check the attributes of the migrator. */
    MIGRATOR_UNCHECKED,

    /**
     * MigratorAttributeProbe, second case: the migration does not check the migrator, and the view over the notes
     * reads with its owner's rights.
     */
    VIEW_DEFINER,

    /** ColdStartProbe: the migration does not create its schema, so a start against an empty database fails. */
    COLD_START,

    /** MigrationCallbackWitnessProbe: the callback before each migration binds no tenant. */
    CALLBACK_UNBOUND,

    /** PermissionBeforeLockProbe: the lock of a scope is decided before the permission. */
    LOCK_FIRST,

    /** ReadOnlySurfaceHeaderProbe: under Kumbuka-Surface: assistant the read-only permission is not checked. */
    READ_ONLY_HEADER,

    /** PermissionRefusalProbe: a caller with read permissions only is refused with ROLE_INSUFFICIENT. */
    REFUSAL_CODE;

    /** The defect named by {@code value}, the content of FIXTURE_DEFECT; a name no defect has refuses the start. */
    public static Defect of(String value) {
        if (value == null || value.isBlank() || value.equals("none")) {
            return NONE;
        }
        return valueOf(value.strip().toUpperCase(Locale.ROOT).replace('-', '_'));
    }
}
