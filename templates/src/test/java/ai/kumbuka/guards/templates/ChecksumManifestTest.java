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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The checksum list of the canonical sources agrees with the files, and the
 * check reports every kind of disagreement.
 */
class ChecksumManifestTest {

    /** The source tree, not the build output: what is committed is what is verified. */
    private static final Path CANONICAL = Path.of("src/main/resources/canonical");

    /** The SHA-256 of the bytes "tenancy\n", computed with sha256sum outside this test. */
    private static final String TENANCY_SHA = "acb19190daf60c27b548182c752368541c0d211abbdd70d0448b96a58de6b9bf";

    @Test
    void the_canonical_sources_of_the_kit_agree_with_their_checksum_list() {
        assertThat(CANONICAL.resolve(ChecksumManifest.MANIFEST)).isRegularFile();
        assertThat(ChecksumManifest.verify(CANONICAL)).isEmpty();
    }

    @Test
    void a_listed_file_with_its_checksum_agrees(@TempDir Path dir) throws IOException {
        write(dir, "tenancy/TenantBound.java", "tenancy\n");
        write(dir, ChecksumManifest.MANIFEST, TENANCY_SHA + "  tenancy/TenantBound.java\n");

        assertThat(ChecksumManifest.verify(dir)).isEmpty();
    }

    @Test
    void reports_a_file_whose_content_differs(@TempDir Path dir) throws IOException {
        write(dir, "tenancy/TenantBound.java", "tenancy, changed\n");
        write(dir, ChecksumManifest.MANIFEST, TENANCY_SHA + "  tenancy/TenantBound.java\n");

        assertThat(ChecksumManifest.verify(dir))
            .containsExactly("tenancy/TenantBound.java: content differs from its checksum in SHA256SUMS");
    }

    @Test
    void reports_a_listed_file_that_is_missing(@TempDir Path dir) throws IOException {
        write(dir, ChecksumManifest.MANIFEST, TENANCY_SHA + "  tenancy/TenantBound.java\n");

        assertThat(ChecksumManifest.verify(dir))
            .containsExactly("tenancy/TenantBound.java: listed in SHA256SUMS but missing");
    }

    @Test
    void reports_a_file_that_is_not_listed_and_ignores_the_readme(@TempDir Path dir) throws IOException {
        write(dir, "logging/Log.java", "log\n");
        write(dir, ChecksumManifest.README, "about\n");
        write(dir, ChecksumManifest.MANIFEST, "");

        assertThat(ChecksumManifest.verify(dir))
            .containsExactly("logging/Log.java: present but not listed in SHA256SUMS");
    }

    @Test
    void reports_a_malformed_line_and_a_repeated_one(@TempDir Path dir) throws IOException {
        write(dir, "tenancy/TenantBound.java", "tenancy\n");
        write(dir, ChecksumManifest.MANIFEST, TENANCY_SHA + "  tenancy/TenantBound.java\n"
            + "not a checksum line\n"
            + TENANCY_SHA + "  tenancy/TenantBound.java\n");

        assertThat(ChecksumManifest.verify(dir)).containsExactly(
            "SHA256SUMS line 2: not in the line format of sha256sum",
            "SHA256SUMS line 3: tenancy/TenantBound.java is listed twice");
    }

    private static void write(Path dir, String path, String content) throws IOException {
        Path file = dir.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.UTF_8);
    }
}
