-- Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
-- SPDX-License-Identifier: AGPL-3.0-only
-- This file is part of Kumbuka and is licensed under the GNU Affero
-- General Public License v3.0 only. See the LICENSE file in the
-- repository root for the full licence text.

-- The notes of the fixture service, its idempotency ledger, and the two tables
-- of the scope directory that the platform writes for a real service: here the
-- probe fixture fills them through its declared SQL file.

CREATE TABLE note (
    id         bigserial PRIMARY KEY,
    tenant_id  uuid        NOT NULL,
    scope      text        NOT NULL,
    title      text        NOT NULL,
    body       text,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL
);

CREATE INDEX idx_note_scope ON note (tenant_id, scope, id);

CREATE TABLE idempotency_key (
    tenant_id     uuid        NOT NULL,
    caller        text        NOT NULL,
    key           text        NOT NULL,
    fingerprint   text        NOT NULL,
    scope         text        NOT NULL,
    note_id       bigint      NOT NULL,
    first_seen_at timestamptz NOT NULL,
    CONSTRAINT uq_idempotency_key_caller UNIQUE (tenant_id, caller, key)
);

CREATE TABLE scope_directory (
    slug      text PRIMARY KEY,
    id        uuid NOT NULL,
    tenant_id uuid NOT NULL
);

CREATE TABLE scope_access (
    slug    text NOT NULL,
    subject text NOT NULL,
    CONSTRAINT uq_scope_access_subject UNIQUE (slug, subject)
);
