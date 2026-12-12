/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Statements are cut where PostgreSQL ends them, comments removed. */
class MigrationsTest {

    @Test
    void a_semicolon_in_a_string_a_quoted_name_or_a_dollar_body_ends_no_statement() {
        List<String> statements = Migrations.statements("""
            -- a comment; with a semicolon
            INSERT INTO t VALUES ('a;b', "c;d");
            CREATE FUNCTION f() RETURNS TRIGGER AS $body$ BEGIN x := 1; END; $body$ LANGUAGE plpgsql;
            /* a block; comment */ SELECT 1
            """);

        assertThat(statements).hasSize(3);
        assertThat(statements.get(0)).isEqualTo("INSERT INTO t VALUES ('a;b', \"c;d\")");
        assertThat(statements.get(1)).contains("x := 1; END;").endsWith("LANGUAGE plpgsql");
        assertThat(statements.get(2)).isEqualTo("SELECT 1");
    }
}
