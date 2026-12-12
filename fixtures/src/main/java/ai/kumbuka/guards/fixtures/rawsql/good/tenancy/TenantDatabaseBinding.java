/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.rawsql.good.tenancy;

import java.sql.Connection;
import java.sql.SQLException;

/** Binds the tenant itself: one statement, on a connection it fetches. */
public class TenantDatabaseBinding {
    public void bind(javax.sql.DataSource source) throws SQLException {
        try (Connection connection = source.getConnection()) {
            connection.prepareStatement("SELECT set_config('app.tenant_id', ?, true)").execute();
        }
    }
}
