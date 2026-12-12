-- Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
-- SPDX-License-Identifier: AGPL-3.0-only
-- This file is part of Kumbuka and is licensed under the GNU Affero
-- General Public License v3.0 only. See the LICENSE file in the
-- repository root for the full licence text.

CREATE TABLE fixture.task (
    id BIGINT PRIMARY KEY
);
-- THE PLANTED DEFECT: names that do not say their table and kind.
CREATE TABLE fixture.note (
    id BIGINT,
    owner_id BIGINT,
    CONSTRAINT note_once UNIQUE (id),
    CONSTRAINT ck_task_positive CHECK (id > 0),
    CONSTRAINT fk_note_owner FOREIGN KEY (owner_id) REFERENCES fixture.task (id)
);
-- CONSTRAINT commented_out CHECK (true)
CREATE INDEX note_owner ON fixture.note (owner_id);
CREATE INDEX idx_note_owner_ok ON fixture.note (owner_id);
