-- Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
-- SPDX-License-Identifier: AGPL-3.0-only
-- This file is part of Kumbuka and is licensed under the GNU Affero
-- General Public License v3.0 only. See the LICENSE file in the
-- repository root for the full licence text.

-- The roles of the fixture service, and beside them a migrator that carries
-- BYPASSRLS: the case of MigratorAttributeProbe in which the service migrates
-- under a migrator row level security does not bind. A role of its own name,
-- so that the sound services of the run, which share the cluster, keep theirs.
-- Run before the service starts. The passwords are test credentials of the kit.

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'fixture_migrator') THEN
        CREATE ROLE fixture_migrator LOGIN PASSWORD 'kit-test-only-migrator' CREATEROLE NOSUPERUSER NOBYPASSRLS;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'kumbuka_fixture') THEN
        CREATE ROLE kumbuka_fixture LOGIN PASSWORD 'kit-test-only-runtime' NOSUPERUSER NOBYPASSRLS;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'fixture_exempt_migrator') THEN
        CREATE ROLE fixture_exempt_migrator LOGIN PASSWORD 'kit-test-only-migrator' CREATEROLE NOSUPERUSER BYPASSRLS;
    END IF;
END
$$;

GRANT CREATE ON DATABASE {database.name} TO fixture_exempt_migrator;
