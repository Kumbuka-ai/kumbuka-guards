/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Comments go and literals stay, read as a lexer reads them. */
class JavaTextTest {

    @Test
    void a_double_slash_in_a_literal_starts_no_comment() {
        String source = "String a = \"memory://scope\"; // gone\n/* gone */ int b;";

        assertThat(JavaText.withoutComments(source))
            .contains("\"memory://scope\"")
            .doesNotContain("gone")
            .hasSameSizeAs(source);
    }

    @Test
    void literals_are_blanked_on_request_and_keep_their_length() {
        String source = "x(\"a ) b\", '\\'', \"\"\"\n  text\n  \"\"\");";

        String bare = JavaText.withoutCommentsAndLiterals(source);
        assertThat(bare).doesNotContain(") b").doesNotContain("text").hasSameSizeAs(source);
    }
}
