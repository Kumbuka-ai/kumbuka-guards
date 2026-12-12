-- Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
-- SPDX-License-Identifier: AGPL-3.0-only
-- This file is part of Kumbuka and is licensed under the GNU Affero
-- General Public License v3.0 only. See the LICENSE file in the
-- repository root for the full licence text.

-- THE PLANTED DEFECT: a file name that is no snake_case, and a rename against the rule.
ALTER TABLE fixture.note RENAME CONSTRAINT ck_task_positive TO note_positive;
ALTER INDEX fixture.idx_note_owner_ok RENAME TO note_owner_index;
