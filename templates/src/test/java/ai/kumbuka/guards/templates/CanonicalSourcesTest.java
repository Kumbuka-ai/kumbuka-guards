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
import java.util.List;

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
