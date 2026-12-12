-- Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
-- SPDX-License-Identifier: AGPL-3.0-only
-- This file is part of Kumbuka and is licensed under the GNU Affero
-- General Public License v3.0 only. See the LICENSE file in the
-- repository root for the full licence text.

-- The two roles of the image this module builds, which the platform creates
-- for a real service: the migrator, which owns the schema and everything in it, and the
-- runtime role, which the service's pool connects as. Neither is a superuser
-- or carries BYPASSRLS. Roles belong to the database cluster, which the
-- services of one run share, so each is created only where it is missing.
-- Run before the service starts. The passwords are test credentials of the kit.

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'fixture_migrator') THEN
        CREATE ROLE fixture_migrator LOGIN PASSWORD 'kit-test-only-migrator' CREATEROLE NOSUPERUSER NOBYPASSRLS;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'kumbuka_fixture') THEN
        CREATE ROLE kumbuka_fixture LOGIN PASSWORD 'kit-test-only-runtime' NOSUPERUSER NOBYPASSRLS;
    END IF;
END
$$;

GRANT CREATE ON DATABASE {database.name} TO fixture_migrator;
