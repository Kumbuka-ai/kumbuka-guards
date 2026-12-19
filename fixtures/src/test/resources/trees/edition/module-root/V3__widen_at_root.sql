-- Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
-- SPDX-License-Identifier: AGPL-3.0-only
-- This file is part of Kumbuka and is licensed under the GNU Affero
-- General Public License v3.0 only. See the LICENSE file in the
-- repository root for the full licence text.

-- The store takes the structure of a record, from a migration directly in the module directory: the type check admits the enterprise types.
ALTER TABLE field DROP CONSTRAINT ck_field_type;
ALTER TABLE field ADD CONSTRAINT ck_field_type CHECK (type IN ('boolean', 'number', 'secret_ref', 'record', 'versioned_ref'));
