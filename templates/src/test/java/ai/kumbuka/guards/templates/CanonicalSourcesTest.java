/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.templates;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The canonical sources are read through their checksum list, and a source
 * set that cannot be copied faithfully is refused as a defect of the kit.
 */
class CanonicalSourcesTest {

    private static final String SITE = ServiceName.canonicalSite() + "\n";

    @Test
    void the_artefact_carries_the_families_and_the_classes_of_the_classification() {
        List<CanonicalSource> sources = CanonicalSources.load().all();

        assertThat(sources).extracting(CanonicalSource::family).containsOnly("tenancy", "logging", "paging", "declaration");
        assertThat(sources).extracting(CanonicalSource::copyPath).containsExactlyInAnyOrder(
            "surface/CanonicalJson.java", "surface/Count.java", "surface/VerbName.java", "domain/Page.java",
            "tenancy/ConfiguredTenantResolver.java", "tenancy/HibernateTenantResolver.java",
            "tenancy/StringUuidConverter.java", "tenancy/TenancyConfigurationGuard.java", "tenancy/TenancyLog.java",
            "tenancy/TenantBindingInterceptor.java", "tenancy/TenantBound.java", "tenancy/TenantContext.java",
            "tenancy/TenantDatabaseBinding.java", "tenancy/TenantMigrationCallback.java",
            "tenancy/TenantRequestFilter.java", "tenancy/TenantResolver.java",
            "tenancy/ThreadLocalTenantContext.java");
        assertThat(sources).allSatisfy(source -> assertThat(source.text())
            .as("%s carries the licence header of the kit", source.path())
            .startsWith("/*\n * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert\n"
                + " * SPDX-License-Identifier: AGPL-3.0-only\n"));
    }

    /**
     * The reading of {@code java:S108}: a statement block holds a statement or
     * at least a comment. Every service compiles the copies under a quality
     * gate that refuses a major finding, and a copy may not depart from its
     * source, so an empty block is a defect of the kit.
     */
    @Test
    void no_canonical_source_carries_an_empty_statement_block() {
        List<String> found = new ArrayList<>();
        CanonicalSources.load().all().forEach(source -> found.addAll(emptyBlocks(source.path(), source.text())));

        assertThat(found).as("empty statement blocks of the canonical sources").isEmpty();
    }

    @Test
    void only_statement_blocks_without_content_are_found() {
        String text = String.join("\n",
            "class A {",                                              // 1
            "    private A() {",                                      // 2 a constructor body: no statement block
            "    }",                                                  // 3
            "    void m(Object v, int[] w) {",                        // 4
            "        switch (v) {",                                   // 5
            "            case null -> { }",                           // 6 found
            "            case String s -> {",                         // 7 found, across a line break
            "            }",                                          // 8
            "            case Integer i -> { /* nothing to check */ }", // 9 a comment is no empty block
            "            default -> m(v, new int[] {});",             // 10 an array initialiser is no block
            "        }",                                              // 11
            "        if (w.length > 0) {}",                           // 12 found
            "        else {\n        }",                                // 13 found
            "        try {} finally { }",                             // 15 found twice (the else spans 13 and 14)
            "        try { m(v, w); } catch (RuntimeException e) { }", // 16 found
            "        while (w.length > 1) { // waits\n        }",      // 17 a comment is no empty block
            "        String t = \"-> { }\"; // -> { }",               // 19 text and comment are no code
            "        Runnable r = () -> { };",                        // 20 found: a lambda body is a statement block
            "        Runnable q = () -> { /* nothing to do */ };",    // 21 a comment explains it like any block
            "    }",
            "    @SuppressWarnings({}) void n() { }",                 // an annotation value, a method body
            "}");

        assertThat(emptyBlocks("x/y/A.java", text)).containsExactly(
            "x/y/A.java line 6 carries an empty block after '->'",
            "x/y/A.java line 7 carries an empty block after '->'",
            "x/y/A.java line 12 carries an empty block after 'if (...)'",
            "x/y/A.java line 13 carries an empty block after 'else'",
            "x/y/A.java line 15 carries an empty block after 'try'",
            "x/y/A.java line 15 carries an empty block after 'finally'",
            "x/y/A.java line 16 carries an empty block after 'catch (...)'",
            "x/y/A.java line 20 carries an empty block after '->'");
    }

    @Test
    void the_class_path_and_the_source_tree_carry_the_same_sources() {
        assertThat(CanonicalSources.load().all())
            .isEqualTo(CanonicalSources.load(Path.of("src/main/resources/canonical")).all());
    }

    @Test
    void a_copy_names_its_class_under_the_base_package() {
        CanonicalSource guard = CanonicalSources.load().all().stream()
            .filter(s -> s.copyPath().equals("tenancy/TenancyConfigurationGuard.java")).findFirst().orElseThrow();

        assertThat(guard.copyClass(ServiceName.of("ai.kumbuka.memory", "memory")))
            .isEqualTo("ai.kumbuka.memory.tenancy.TenancyConfigurationGuard");
        assertThat(guard.layer()).isEqualTo("tenancy");
    }

    @Test
    void refuses_a_source_whose_checksum_differs(@TempDir Path dir) throws IOException {
        write(dir, "tenancy/tenancy/A.java", SITE);
        write(dir, ChecksumManifest.MANIFEST, "0".repeat(64) + "  tenancy/tenancy/A.java\n");

        assertThatThrownBy(() -> CanonicalSources.load(dir))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("tenancy/tenancy/A.java differs from its checksum");
    }

    @Test
    void refuses_a_set_without_the_named_site_or_with_two(@TempDir Path dir) throws IOException {
        manifest(dir, "tenancy/tenancy/A.java", "class A {}\n");
        assertThatThrownBy(() -> CanonicalSources.load(dir))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("carry 0 named sites");

        manifest(dir, "tenancy/tenancy/A.java", SITE + SITE);
        assertThatThrownBy(() -> CanonicalSources.load(dir))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("carry 2 named sites");
    }

    @Test
    void refuses_the_placeholder_package_outside_a_declaration(@TempDir Path dir) throws IOException {
        manifest(dir, "tenancy/tenancy/A.java", SITE + "/** See ai.kumbuka.template.tenancy.B. */\n");

        assertThatThrownBy(() -> CanonicalSources.load(dir))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("tenancy/tenancy/A.java line 2 names the placeholder package");
    }

    @Test
    void refuses_a_path_that_is_no_family_package_and_class(@TempDir Path dir) throws IOException {
        manifest(dir, "tenancy/A.java", SITE);

        assertThatThrownBy(() -> CanonicalSources.load(dir))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("is not <family>/<package>/<Class>.java");
    }

    @Test
    void a_canonical_table_is_verified_and_is_no_source(@TempDir Path dir) throws IOException {
        write(dir, "tenancy/tenancy/A.java", SITE);
        write(dir, "refusal/codes.tsv", "code\n");
        write(dir, ChecksumManifest.MANIFEST, ChecksumManifest.sha256(dir.resolve("refusal/codes.tsv"))
            + "  refusal/codes.tsv\n" + ChecksumManifest.sha256(dir.resolve("tenancy/tenancy/A.java"))
            + "  tenancy/tenancy/A.java\n");

        assertThat(CanonicalSources.load(dir).all()).extracting(CanonicalSource::path)
            .containsExactly("tenancy/tenancy/A.java");
        assertThat(CanonicalSources.data(dir, "refusal/codes.tsv")).isEqualTo("code\n");

        write(dir, "refusal/codes.tsv", "code, changed\n");
        assertThatThrownBy(() -> CanonicalSources.load(dir))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("refusal/codes.tsv differs from its checksum");
        assertThatThrownBy(() -> CanonicalSources.data(dir, "refusal/codes.tsv"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("the canonical table refusal/codes.tsv differs from its checksum");
    }

    @Test
    void refuses_a_table_the_list_does_not_name_and_a_data_file_below_a_package(@TempDir Path dir)
            throws IOException {
        manifest(dir, "tenancy/tenancy/A.java", SITE);
        write(dir, "refusal/codes.tsv", "code\n");
        assertThatThrownBy(() -> CanonicalSources.data(dir, "refusal/codes.tsv"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("refusal/codes.tsv is not listed in SHA256SUMS");

        manifest(dir, "refusal/surface/codes.tsv", "code\n");
        assertThatThrownBy(() -> CanonicalSources.load(dir))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("is not <family>/<package>/<Class>.java");
    }

    private static final Set<String> STATEMENT_KEYWORDS = Set.of("else", "try", "finally", "do");
    private static final Set<String> STATEMENT_HEADS = Set.of("if", "while", "for", "switch", "synchronized",
        "catch", "try");

    /**
     * The empty statement blocks of a Java text, each as its path, its line and
     * what it follows: a block that holds nothing but whitespace after an
     * arrow, of a switch rule or of a lambda, after {@code else}, {@code try},
     * {@code finally} or {@code do}, or after the parenthesis of an
     * {@code if}, {@code while}, {@code for}, {@code switch},
     * {@code synchronized}, {@code catch} or {@code try}. A block with a
     * comment is not empty; an array initialiser, an annotation value and the
     * body of a method or constructor are no statement blocks. Comments, texts
     * and characters are read past, so a brace inside them is no brace. An
     * empty lambda body is reported on purpose, like an empty switch arm: a
     * lambda that has nothing to do says so in a comment, as any other block
     * does.
     */
    private static List<String> emptyBlocks(String path, String text) {
        boolean[] code = codeMask(text);
        List<String> found = new ArrayList<>();
        for (int i = 0; i < text.length(); i++) {
            if (!code[i] || text.charAt(i) != '{') {
                continue;
            }
            int next = i + 1;
            while (next < text.length() && Character.isWhitespace(text.charAt(next))) {
                next++;
            }
            if (next >= text.length() || text.charAt(next) != '}' || !code[next]) {
                continue;
            }
            String after = blockHead(text, code, i);
            if (after != null) {
                found.add(path + " line " + line(text, i) + " carries an empty block after '" + after + "'");
            }
        }
        return found;
    }

    /** What a block at {@code brace} follows where that makes it a statement block, else null. */
    private static String blockHead(String text, boolean[] code, int brace) {
        int end = previousCode(text, code, brace - 1);
        if (end < 0) {
            return null;
        }
        if (end > 0 && text.charAt(end) == '>' && text.charAt(end - 1) == '-') {
            return "->";
        }
        if (text.charAt(end) == ')') {
            int open = matchingOpen(text, code, end);
            String word = open < 0 ? "" : wordBefore(text, code, open);
            return STATEMENT_HEADS.contains(word) ? word + " (...)" : null;
        }
        String word = wordBefore(text, code, end + 1);
        return STATEMENT_KEYWORDS.contains(word) ? word : null;
    }

    private static int matchingOpen(String text, boolean[] code, int close) {
        int depth = 0;
        for (int i = close; i >= 0; i--) {
            if (!code[i]) {
                continue;
            }
            char c = text.charAt(i);
            if (c == ')') {
                depth++;
            } else if (c == '(' && --depth == 0) {
                return i;
            }
        }
        return -1;
    }

    /** The identifier that ends right before {@code before}, past whitespace and comments. */
    private static String wordBefore(String text, boolean[] code, int before) {
        int end = previousCode(text, code, before - 1);
        int start = end;
        while (start >= 0 && code[start] && Character.isJavaIdentifierPart(text.charAt(start))) {
            start--;
        }
        return end < 0 ? "" : text.substring(start + 1, end + 1);
    }

    private static int previousCode(String text, boolean[] code, int from) {
        int i = from;
        while (i >= 0 && (!code[i] || Character.isWhitespace(text.charAt(i)))) {
            i--;
        }
        return i;
    }

    /** For every character: true where it is code, false inside a comment, a text or a character literal. */
    private static boolean[] codeMask(String text) {
        boolean[] code = new boolean[text.length()];
        int i = 0;
        while (i < text.length()) {
            int end;
            if (text.startsWith("//", i)) {
                end = text.indexOf('\n', i);
                end = end < 0 ? text.length() : end;
            } else if (text.startsWith("/*", i)) {
                end = text.indexOf("*/", i + 2);
                end = end < 0 ? text.length() : end + 2;
            } else if (text.startsWith("\"\"\"", i)) {
                end = text.indexOf("\"\"\"", i + 3);
                end = end < 0 ? text.length() : end + 3;
            } else if (text.charAt(i) == '"' || text.charAt(i) == '\'') {
                end = literalEnd(text, i);
            } else {
                code[i] = true;
                i++;
                continue;
            }
            i = end;
        }
        return code;
    }

    private static int literalEnd(String text, int open) {
        char quote = text.charAt(open);
        int i = open + 1;
        while (i < text.length() && text.charAt(i) != quote) {
            i += text.charAt(i) == '\\' ? 2 : 1;
        }
        return Math.min(i + 1, text.length());
    }

    private static int line(String text, int position) {
        return (int) text.substring(0, position).chars().filter(c -> c == '\n').count() + 1;
    }

    private static void manifest(Path dir, String path, String text) throws IOException {
        write(dir, path, text);
        write(dir, ChecksumManifest.MANIFEST, ChecksumManifest.sha256(dir.resolve(path)) + "  " + path + "\n");
    }

    private static void write(Path dir, String path, String content) throws IOException {
        Path file = dir.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.UTF_8);
    }
}
