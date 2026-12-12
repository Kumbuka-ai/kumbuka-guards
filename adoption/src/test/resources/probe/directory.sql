-- Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
-- SPDX-License-Identifier: AGPL-3.0-only
-- This file is part of Kumbuka and is licensed under the GNU Affero
-- General Public License v3.0 only. See the LICENSE file in the
-- repository root for the full licence text.

-- The scope directory of the image this module builds, which the platform
-- keeps for a real service, and the seed of the database probes. In the tenant the service
-- is bound to: the visible scope, which the two writers of the kit realm may
-- write in and the reader may read; a locked scope the writer and the reader
-- see; and a scope with a seeded note that nobody is granted. In the other
-- tenant: a scope with one note, which only the member of that tenant sees.
-- Every tenant-bound table holds rows of both tenants, so that the database
-- probes tell a policy apart from an empty table. Run once the service has
-- migrated its schema, as the owner of the database, past every policy.

INSERT INTO fixture.scope_directory (slug, id, tenant_id, locked) VALUES
    ('probe-notes', '3d1f5b7a-9c2e-4a6b-8d0f-2e4c6a8b0d1f', '{tenant.a}', false),
    ('locked-notes', '8e0a2c4f-6b1d-4e3a-9c5f-7d2b4a6e8c0b', '{tenant.a}', true),
    ('seed-notes', '1b3d5f7a-2c4e-4a6c-8e0b-9d1f3a5c7e2b', '{tenant.a}', false),
    ('other-notes', '6b8d0f2a-4c6e-4b8a-9d1f-3a5c7e9b1d2f', '{tenant.b}', false);

INSERT INTO fixture.scope_access (slug, subject, tenant_id, permission) VALUES
    ('probe-notes', '{subject.writer}', '{tenant.a}', 'write'),
    ('probe-notes', '{subject.second}', '{tenant.a}', 'write'),
    ('probe-notes', '{subject.reader}', '{tenant.a}', 'read'),
    ('locked-notes', '{subject.writer}', '{tenant.a}', 'write'),
    ('locked-notes', '{subject.reader}', '{tenant.a}', 'read'),
    ('other-notes', '{subject.other}', '{tenant.b}', 'write');

INSERT INTO fixture.note (id, tenant_id, scope, title, created_at, updated_at) VALUES
    (900000001, '{tenant.b}', 'other-notes', 'a note of the other tenant', now(), now()),
    (900000002, '{tenant.a}', 'seed-notes', 'a seeded note of the bound tenant', now(), now());

INSERT INTO fixture.idempotency_key (tenant_id, caller, key, fingerprint, scope, note_id, first_seen_at) VALUES
    ('{tenant.a}', 'seed', 'seed-a', 'seed', 'seed-notes', 900000002, now()),
    ('{tenant.b}', 'seed', 'seed-b', 'seed', 'other-notes', 900000001, now());
