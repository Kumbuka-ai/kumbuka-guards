-- Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
-- SPDX-License-Identifier: AGPL-3.0-only
-- This file is part of Kumbuka and is licensed under the GNU Affero
-- General Public License v3.0 only. See the LICENSE file in the
-- repository root for the full licence text.

-- The tenancy of the fixture service, additive to V1: the roles are checked,
-- every table is bound to its tenant by a forced policy, and the runtime role
-- is granted what the service needs, table by table (C19.4, ADR-0001,
-- ADR-0005). The placeholders are set by MigrationSettings: ${runtime} is the
-- runtime role, and the two checks are switched off only by a planted defect.

-- Neither the migrator, which owns every relation here, nor the runtime role
-- may be exempt from row level security: the chain refuses, it does not repair.
DO $$
DECLARE
    is_super  boolean;
    is_bypass boolean;
BEGIN
    IF '${check_migrator}' = 'true' THEN
        SELECT rolsuper, rolbypassrls INTO is_super, is_bypass FROM pg_catalog.pg_roles WHERE rolname = current_user;
        IF is_super OR is_bypass THEN
            RAISE EXCEPTION 'the migrating role % carries superuser=% bypassrls=%; migrate as a role that carries '
                'neither', current_user, is_super, is_bypass;
        END IF;
    END IF;
    IF '${check_runtime}' = 'true' THEN
        SELECT rolsuper, rolbypassrls INTO is_super, is_bypass FROM pg_catalog.pg_roles WHERE rolname = '${runtime}';
        IF is_super OR is_bypass THEN
            RAISE EXCEPTION 'the runtime role % carries superuser=% bypassrls=%; either makes every policy of this '
                'schema inert, so recreate the role without them', '${runtime}', is_super, is_bypass;
        END IF;
    END IF;
END
$$;

-- The tenant of an access row, the permission it grants, and the lock of a scope.
ALTER TABLE scope_access ADD COLUMN tenant_id uuid;
ALTER TABLE scope_access ADD COLUMN permission text NOT NULL DEFAULT 'write'
    CONSTRAINT ck_scope_access_permission CHECK (permission IN ('write', 'read'));
ALTER TABLE scope_directory ADD COLUMN locked boolean NOT NULL DEFAULT false;

ALTER TABLE note ENABLE ROW LEVEL SECURITY;
ALTER TABLE note FORCE ROW LEVEL SECURITY;
CREATE POLICY note_tenant_isolation ON note
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);

ALTER TABLE idempotency_key ENABLE ROW LEVEL SECURITY;
ALTER TABLE idempotency_key FORCE ROW LEVEL SECURITY;
CREATE POLICY idempotency_key_tenant_isolation ON idempotency_key
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);

ALTER TABLE scope_directory ENABLE ROW LEVEL SECURITY;
ALTER TABLE scope_directory FORCE ROW LEVEL SECURITY;
CREATE POLICY scope_directory_tenant_isolation ON scope_directory
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);

ALTER TABLE scope_access ENABLE ROW LEVEL SECURITY;
ALTER TABLE scope_access FORCE ROW LEVEL SECURITY;
CREATE POLICY scope_access_tenant_isolation ON scope_access
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);

-- The runtime role reaches the schema and holds what the service does, nothing
-- on the migration history and nothing that lets it create.
REVOKE ALL ON SCHEMA fixture FROM PUBLIC;
GRANT USAGE ON SCHEMA fixture TO "${runtime}";
GRANT SELECT, INSERT, UPDATE, DELETE ON note TO "${runtime}";
GRANT USAGE ON SEQUENCE note_id_seq TO "${runtime}";
GRANT SELECT, INSERT, UPDATE, DELETE ON idempotency_key TO "${runtime}";
GRANT SELECT ON scope_directory TO "${runtime}";
GRANT SELECT ON scope_access TO "${runtime}";
