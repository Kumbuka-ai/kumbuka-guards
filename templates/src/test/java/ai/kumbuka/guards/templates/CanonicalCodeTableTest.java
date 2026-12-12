/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.templates;

import ai.kumbuka.guards.templates.CanonicalCodeTable.Binding;
import ai.kumbuka.guards.templates.CanonicalCodeTable.Row;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The canonical code table is the table of C8.7, row for row, and a table the
 * kit cannot read faithfully is refused as a defect of the kit.
 *
 * <p>The expectation below is written out from C8.7 of the contract at the
 * commit canonical/README.md names, in the contract's order; it is a second
 * transcription, so that an edit of the table that keeps its checksum list in
 * step is still seen here.
 */
class CanonicalCodeTableTest {

    /** C8.7, code and status, in the contract's order. */
    private static final Map<String, Integer> C8_7 = new LinkedHashMap<>();

    static {
        C8_7.put("PAYLOAD_MALFORMED", 400);
        C8_7.put("ADDRESS_MALFORMED", 400);
        C8_7.put("ADDRESS_TRUNCATED", 405);
        C8_7.put("ARGUMENT_UNKNOWN", 400);
        C8_7.put("ARGUMENT_MISSING", 400);
        C8_7.put("ARGUMENT_INVALID", 400);
        C8_7.put("HEADER_INVALID", 400);
        C8_7.put("VALUE_UNDECLARED", 422);
        C8_7.put("PREDICATE_UNKNOWN", 422);
        C8_7.put("SELECTOR_UNDECLARED", 422);
        C8_7.put("SELECTOR_WITHDRAWN", 422);
        C8_7.put("VERB_NOT_CARRIED", 405);
        C8_7.put("CONFLICT_TOKEN_MISSING", 428);
        C8_7.put("CONFLICT_TOKEN_STALE", 412);
        C8_7.put("ADDRESS_OCCUPIED", 409);
        C8_7.put("IDEMPOTENCY_KEY_REUSED", 409);
        C8_7.put("CLAIM_HELD", 409);
        C8_7.put("CLAIM_ABSENT", 409);
        C8_7.put("RECEIPT_WRONG", 409);
        C8_7.put("DRAW_EMPTY", 409);
        C8_7.put("TRANSITION_REFUSED", 409);
        C8_7.put("ROLE_INSUFFICIENT", 403);
        C8_7.put("SCOPE_READ_ONLY", 403);
        C8_7.put("PROCESS_RULE_VIOLATED", 403);
        C8_7.put("ACTOR_DELEGATED", 403);
        C8_7.put("SCOPE_LOCKED", 409);
        C8_7.put("PAGE_SIZE_REJECTED", 400);
        C8_7.put("CURSOR_FOREIGN", 400);
        C8_7.put("CURSOR_MALFORMED", 400);
        C8_7.put("SORT_UNDECLARED", 400);
        C8_7.put("NOT_FOUND", 404);
        C8_7.put("UNEXPECTED_FAILURE", 500);
    }

    @Test
    void the_table_is_the_table_of_c8_7_in_its_order() {
        Map<String, Integer> read = new LinkedHashMap<>();
        CanonicalCodeTable.load().rows().forEach(row -> read.put(row.code(), row.status()));

        assertThat(read).containsExactlyEntriesOf(C8_7);
    }

    @Test
    void the_codes_every_service_carries_are_those_whose_condition_the_contract_gives_every_service() {
        assertThat(CanonicalCodeTable.load().rows().stream().filter(r -> r.binding() == Binding.EVERY)
                .map(Row::code))
            .containsExactly("PAYLOAD_MALFORMED", "ADDRESS_MALFORMED", "ADDRESS_TRUNCATED", "ARGUMENT_UNKNOWN",
                "ARGUMENT_MISSING", "ARGUMENT_INVALID", "HEADER_INVALID", "VERB_NOT_CARRIED",
                "CONFLICT_TOKEN_MISSING", "CONFLICT_TOKEN_STALE", "IDEMPOTENCY_KEY_REUSED", "SCOPE_READ_ONLY",
                "SCOPE_LOCKED", "PAGE_SIZE_REJECTED", "CURSOR_FOREIGN", "CURSOR_MALFORMED", "SORT_UNDECLARED",
                "NOT_FOUND", "UNEXPECTED_FAILURE");
    }

    @Test
    void the_members_are_the_list_of_c8_7_and_the_rows_name_theirs_beyond_attempted() {
        CanonicalCodeTable table = CanonicalCodeTable.load();

        assertThat(table.members()).containsExactly("offenders", "accepts", "attempted", "state", "next",
            "waiting_for", "address", "conflict_token", "fields", "service", "children", "addresses",
            "confirmation", "reference");
        assertThat(table.row("CONFLICT_TOKEN_STALE").orElseThrow().members())
            .containsExactly("address", "conflict_token", "fields", "service", "state", "next", "waiting_for");
        assertThat(table.row("NOT_FOUND").orElseThrow().members()).isEmpty();
        assertThat(table.row("UNEXPECTED_FAILURE").orElseThrow().members()).containsExactly("reference");
        assertThat(table.rows()).allSatisfy(row -> assertThat(row.members()).doesNotContain("attempted"));
    }

    @Test
    void the_class_path_and_the_source_tree_carry_the_same_table() {
        assertThat(CanonicalCodeTable.load())
            .isEqualTo(CanonicalCodeTable.load(Path.of("src/main/resources/canonical")));
    }

    @Test
    void refuses_a_table_whose_checksum_differs(@TempDir Path dir) throws IOException {
        tables(dir, "code\tstatus\tbinding\tmembers\tcondition\nNOT_FOUND\t404\tevery\t-\tabsent\n");
        write(dir, CanonicalCodeTable.CODES,
            "code\tstatus\tbinding\tmembers\tcondition\nNOT_FOUND\t410\tevery\t-\tabsent\n");

        assertThatThrownBy(() -> CanonicalCodeTable.load(dir))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("the canonical table refusal/shared-codes.tsv differs from its checksum");
    }

    @Test
    void refuses_a_malformed_row() throws IOException {
        String header = "code\tstatus\tbinding\tmembers\tcondition\n";
        String members = "member\noffenders\n";

        assertThatThrownBy(() -> CanonicalCodeTable.parse(header + "NOT_FOUND\t404\tevery\t-\tabsent\n"
                + "NOT_FOUND\t404\tevery\t-\tabsent\n", members))
            .hasMessageContaining("line 3 NOT_FOUND stands twice");
        assertThatThrownBy(() -> CanonicalCodeTable.parse(header + "NOT_FOUND\t4040\tevery\t-\tabsent\n", members))
            .hasMessageContaining("line 2 '4040' is no HTTP status");
        assertThatThrownBy(() -> CanonicalCodeTable.parse(header + "NOT_FOUND\t404\tsome\t-\tabsent\n", members))
            .hasMessageContaining("line 2 'some' is no binding");
        assertThatThrownBy(() -> CanonicalCodeTable.parse(header + "NOT_FOUND\t404\tevery\tholder\tabsent\n",
                members))
            .hasMessageContaining("line 2 names holder, which the list of members lacks");
        assertThatThrownBy(() -> CanonicalCodeTable.parse(header + "Missing\t404\tevery\t-\tabsent\n", members))
            .hasMessageContaining("line 2 'Missing' is no code");
        assertThatThrownBy(() -> CanonicalCodeTable.parse(header + "NOT_FOUND\t404\tevery\t-\n", members))
            .hasMessageContaining("line 2 has 4 columns; the table has 5");
        assertThatThrownBy(() -> CanonicalCodeTable.parse("code\tstatus\nNOT_FOUND\t404\n", members))
            .hasMessageContaining("does not open with its header");
        assertThatThrownBy(() -> CanonicalCodeTable.parse(header, members))
            .hasMessageContaining("holds no row");
    }

    private static void tables(Path dir, String codes) throws IOException {
        write(dir, CanonicalCodeTable.CODES, codes);
        write(dir, CanonicalCodeTable.MEMBERS, "member\noffenders\n");
        write(dir, ChecksumManifest.MANIFEST,
            ChecksumManifest.sha256(dir.resolve(CanonicalCodeTable.MEMBERS)) + "  " + CanonicalCodeTable.MEMBERS + "\n"
                + ChecksumManifest.sha256(dir.resolve(CanonicalCodeTable.CODES)) + "  " + CanonicalCodeTable.CODES
                + "\n");
    }

    private static void write(Path dir, String path, String content) throws IOException {
        Path file = dir.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.UTF_8);
    }
}
