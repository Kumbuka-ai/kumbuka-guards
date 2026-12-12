-- Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
-- SPDX-License-Identifier: AGPL-3.0-only
-- This file is part of Kumbuka and is licensed under the GNU Affero
-- General Public License v3.0 only. See the LICENSE file in the
-- repository root for the full licence text.

CREATE TABLE fixture.task (
    id BIGINT PRIMARY KEY
);
CREATE TABLE fixture.note (
    id BIGINT,
    owner_id BIGINT,
    CONSTRAINT pk_note PRIMARY KEY (id),
    CONSTRAINT note_once UNIQUE (id),
    CONSTRAINT ck_note_positive CHECK (id > 0),
    CONSTRAINT fk_note_task_owner FOREIGN KEY (owner_id) REFERENCES fixture.task (id)
);
CREATE INDEX idx_note_owner ON fixture.note (owner_id);
CREATE UNIQUE INDEX uq_note_owner_id ON fixture.note (owner_id, id);
