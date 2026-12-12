-- Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
-- SPDX-License-Identifier: AGPL-3.0-only
-- This file is part of Kumbuka and is licensed under the GNU Affero
-- General Public License v3.0 only. See the LICENSE file in the
-- repository root for the full licence text.

-- A migration that carries DML, run by the migrator under forced row level
-- security: it writes a row only for the tenant the migration callback bound.
-- Without the binding the tenant is NULL and the migration fails.
INSERT INTO note (tenant_id, title)
VALUES (NULLIF(current_setting('app.tenant_id', true), '')::uuid, 'seeded by a migration');
