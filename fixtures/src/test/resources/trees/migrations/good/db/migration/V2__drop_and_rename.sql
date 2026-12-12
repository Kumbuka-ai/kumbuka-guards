-- Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
-- SPDX-License-Identifier: AGPL-3.0-only
-- This file is part of Kumbuka and is licensed under the GNU Affero
-- General Public License v3.0 only. See the LICENSE file in the
-- repository root for the full licence text.

CREATE INDEX note_scratch ON fixture.note (id);
DROP INDEX fixture.note_scratch;
ALTER INDEX fixture.idx_note_owner RENAME TO idx_note_owner_id;
ALTER TABLE fixture.note ADD COLUMN legacy_id BIGINT;
ALTER TABLE fixture.note ADD CONSTRAINT legacy_reference FOREIGN KEY (legacy_id) REFERENCES fixture.task (id);
