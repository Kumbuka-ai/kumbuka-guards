/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.rawsql.bad.repository;

import java.sql.Connection;
import java.sql.SQLException;

/** A repository that fetches a connection without a binding. */
public class ConnectionReader {
    public boolean valid(javax.sql.DataSource source) throws SQLException {
        try (Connection connection = source.getConnection()) {
            return connection.isValid(1);
        }
    }
}
