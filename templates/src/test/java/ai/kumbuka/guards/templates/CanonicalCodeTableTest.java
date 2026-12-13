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
 * The canonical code table is the table of C8.7, row for row, its conditions
 * in the contract's words, and a table the kit cannot read faithfully is
 * refused as a defect of the kit.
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

    /**
     * C8.7, code and condition, in the contract's order: the column Condition
     * of the table, word for word, with the code marks of the Markdown left
     * out.
     */
    private static final Map<String, String> C8_7_CONDITIONS = new LinkedHashMap<>();

    static {
        C8_7_CONDITIONS.put("PAYLOAD_MALFORMED",
            "body not parseable or not an object");
        C8_7_CONDITIONS.put("ADDRESS_MALFORMED",
            "address not in the grammar");
        C8_7_CONDITIONS.put("ADDRESS_TRUNCATED",
            "write to an address without identifier");
        C8_7_CONDITIONS.put("ARGUMENT_UNKNOWN",
            "unknown argument, also inside fields");
        C8_7_CONDITIONS.put("ARGUMENT_MISSING",
            "mandatory argument missing");
        C8_7_CONDITIONS.put("ARGUMENT_INVALID",
            "value outside its declared form");
        C8_7_CONDITIONS.put("HEADER_INVALID",
            "Kumbuka-Surface with another value or more than once (C14.5)");
        C8_7_CONDITIONS.put("VALUE_UNDECLARED",
            "value not in the vocabulary of the scope");
        C8_7_CONDITIONS.put("PREDICATE_UNKNOWN",
            "filter on an undeclared field");
        C8_7_CONDITIONS.put("SELECTOR_UNDECLARED",
            "selector not declared in the scope");
        C8_7_CONDITIONS.put("SELECTOR_WITHDRAWN",
            "selector withdrawn");
        C8_7_CONDITIONS.put("VERB_NOT_CARRIED",
            "verb unknown or not carried at this address");
        C8_7_CONDITIONS.put("CONFLICT_TOKEN_MISSING",
            "conflict token missing");
        C8_7_CONDITIONS.put("CONFLICT_TOKEN_STALE",
            "conflict token stale");
        C8_7_CONDITIONS.put("ADDRESS_OCCUPIED",
            "address occupied on create");
        C8_7_CONDITIONS.put("IDEMPOTENCY_KEY_REUSED",
            "idempotency key spent within 24 hours, and its first result cannot be answered again: another "
                + "call, other arguments, or the object it produced no longer exists (C10.4)");
        C8_7_CONDITIONS.put("CLAIM_HELD",
            "object held by someone else");
        C8_7_CONDITIONS.put("CLAIM_ABSENT",
            "call needs a hold and none stands for the caller: nobody holds the object, or the caller's lease"
                + " has ended, whatever receipt it presents");
        C8_7_CONDITIONS.put("RECEIPT_WRONG",
            "a hold stands and the receipt presented is not the holder's");
        C8_7_CONDITIONS.put("DRAW_EMPTY",
            "nothing to draw");
        C8_7_CONDITIONS.put("TRANSITION_REFUSED",
            "transition refused by state");
        C8_7_CONDITIONS.put("ROLE_INSUFFICIENT",
            "the caller holds a permission of the service, not the one the call declares, and its permissions"
                + " of the service are not read permissions only");
        C8_7_CONDITIONS.put("SCOPE_READ_ONLY",
            "the caller's permissions of the service are read permissions only (<service>.<object>.read), and"
                + " the call declares another");
        C8_7_CONDITIONS.put("PROCESS_RULE_VIOLATED",
            "a process rule of the instance refuses the caller at this step, the permission being held "
                + "(DEC-0054)");
        C8_7_CONDITIONS.put("ACTOR_DELEGATED",
            "the call is reserved for a person acting directly and comes from a delegated identity (DEC-0053,"
                + " C15.6)");
        C8_7_CONDITIONS.put("SCOPE_LOCKED",
            "scope locked: it refuses every write the caller's permissions admit, decided after the "
                + "permission");
        C8_7_CONDITIONS.put("PAGE_SIZE_REJECTED",
            "page size outside 1 to 200");
        C8_7_CONDITIONS.put("CURSOR_FOREIGN",
            "cursor of another query");
        C8_7_CONDITIONS.put("CURSOR_MALFORMED",
            "cursor not readable");
        C8_7_CONDITIONS.put("SORT_UNDECLARED",
            "sort field not declared");
        C8_7_CONDITIONS.put("NOT_FOUND",
            "absent, invisible or unroutable");
        C8_7_CONDITIONS.put("UNEXPECTED_FAILURE",
            "unanticipated failure");
    }

    @Test
    void the_table_is_the_table_of_c8_7_in_its_order() {
        Map<String, Integer> read = new LinkedHashMap<>();
        CanonicalCodeTable.load().rows().forEach(row -> read.put(row.code(), row.status()));

        assertThat(read).containsExactlyEntriesOf(C8_7);
    }

    @Test
    void every_condition_is_the_contract_s_wording() {
        Map<String, String> read = new LinkedHashMap<>();
        CanonicalCodeTable.load().rows().forEach(row -> read.put(row.code(), row.condition()));

        assertThat(read)
            .as("the column condition carries the wording of C8.7 for every row, as CanonicalCodeTable promises")
            .containsExactlyEntriesOf(C8_7_CONDITIONS);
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
