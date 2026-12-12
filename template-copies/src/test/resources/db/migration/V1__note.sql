-- Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
-- SPDX-License-Identifier: AGPL-3.0-only
-- This file is part of Kumbuka and is licensed under the GNU Affero
-- General Public License v3.0 only. See the LICENSE file in the
-- repository root for the full licence text.

-- A tenant-bound table as the services lay theirs down (C19.4): row level
-- security forced, the policy reading the transaction-local binding through
-- NULLIF, and the runtime role holding enumerated grants only.
CREATE TABLE note (
    id        bigserial PRIMARY KEY,
    tenant_id uuid      NOT NULL,
    title     text      NOT NULL
);

ALTER TABLE note ENABLE ROW LEVEL SECURITY;
ALTER TABLE note FORCE ROW LEVEL SECURITY;

CREATE POLICY note_tenant ON note
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);

GRANT USAGE ON SCHEMA copies TO kumbuka_copies;
GRANT SELECT, INSERT ON note TO kumbuka_copies;
GRANT USAGE ON SEQUENCE note_id_seq TO kumbuka_copies;
