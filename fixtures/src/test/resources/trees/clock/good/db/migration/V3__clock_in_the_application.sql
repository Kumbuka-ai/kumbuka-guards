-- Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
-- SPDX-License-Identifier: AGPL-3.0-only
-- This file is part of Kumbuka and is licensed under the GNU Affero
-- General Public License v3.0 only. See the LICENSE file in the
-- repository root for the full licence text.

-- The application writes the token from its clock: the trigger and the default go.
-- CREATE TRIGGER in_a_comment BEFORE UPDATE ON fixture.task FOR EACH ROW EXECUTE FUNCTION fixture.stamp();
DROP TRIGGER task_stamp ON fixture.task;
ALTER TABLE fixture.task ALTER COLUMN updated_at DROP DEFAULT;
