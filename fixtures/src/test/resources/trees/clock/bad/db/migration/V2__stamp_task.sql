-- Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
-- SPDX-License-Identifier: AGPL-3.0-only
-- This file is part of Kumbuka and is licensed under the GNU Affero
-- General Public License v3.0 only. See the LICENSE file in the
-- repository root for the full licence text.

-- THE PLANTED DEFECT: a trigger stamps the token column with the database's time.
CREATE FUNCTION fixture.stamp() RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at := clock_timestamp();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;
CREATE TRIGGER task_stamp BEFORE UPDATE ON fixture.task
    FOR EACH ROW EXECUTE FUNCTION fixture.stamp();
