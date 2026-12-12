-- Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
-- SPDX-License-Identifier: AGPL-3.0-only
-- This file is part of Kumbuka and is licensed under the GNU Affero
-- General Public License v3.0 only. See the LICENSE file in the
-- repository root for the full licence text.

-- A view over the notes, read with the caller's rights, so that the policies of
-- its base table bind whoever reads it whatever role owns it. ${view_invoker}
-- is false only where a red proof plants a view read with its owner's rights.
CREATE VIEW note_summary WITH (security_invoker = ${view_invoker}) AS
    SELECT tenant_id, scope, count(*) AS notes FROM note GROUP BY tenant_id, scope;
