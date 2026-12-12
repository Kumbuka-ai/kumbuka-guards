-- Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
-- SPDX-License-Identifier: AGPL-3.0-only
-- This file is part of Kumbuka and is licensed under the GNU Affero
-- General Public License v3.0 only. See the LICENSE file in the
-- repository root for the full licence text.

-- The scope directory of the image this module builds, which the platform
-- keeps for a real service: the visible scope in the tenant the service is bound to, which
-- the two writers of the kit realm see, and a scope of the other tenant with
-- one note, which neither sees. Run once the service has migrated its schema.

INSERT INTO fixture.scope_directory (slug, id, tenant_id) VALUES
    ('probe-notes', '3d1f5b7a-9c2e-4a6b-8d0f-2e4c6a8b0d1f', '{tenant.a}'),
    ('other-notes', '6b8d0f2a-4c6e-4b8a-9d1f-3a5c7e9b1d2f', '{tenant.b}');

INSERT INTO fixture.scope_access (slug, subject) VALUES
    ('probe-notes', '{subject.writer}'),
    ('probe-notes', '{subject.second}'),
    ('other-notes', '{subject.other}');

INSERT INTO fixture.note (id, tenant_id, scope, title, created_at, updated_at) VALUES
    (900000001, '{tenant.b}', 'other-notes', 'a note of the other tenant', now(), now());
