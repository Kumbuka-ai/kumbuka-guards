/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.templates;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The rewriting between a canonical source and its copy touches the package
 * and import declarations and the one named site, and nothing else; its
 * reversal takes a copy back exactly, and nothing more.
 */
class ServiceNameTest {

    private static final ServiceName MEMORY = ServiceName.of("ai.kumbuka.memory", "memory");

    private static final String CANONICAL = """
        package ai.kumbuka.template.tenancy;

        import ai.kumbuka.template.surface.Count;
        import static ai.kumbuka.template.domain.Page.of;
        import ai.kumbuka.templates.Other;
        import java.util.UUID;

        /** Mentions template, "template" and ai.kumbuka.template in prose. */
        public class TenancyConfigurationGuard {
            public static final String SERVICE = "template";
            static final String OTHER = "template";
            public static final String SERVICE = "template"; // a trailing comment is no site
        }
        """;

    private static final String COPY = """
        package ai.kumbuka.memory.tenancy;

        import ai.kumbuka.memory.surface.Count;
        import static ai.kumbuka.memory.domain.Page.of;
        import ai.kumbuka.templates.Other;
        import java.util.UUID;

        /** Mentions template, "template" and ai.kumbuka.template in prose. */
        public class TenancyConfigurationGuard {
            public static final String SERVICE = "memory";
            static final String OTHER = "template";
            public static final String SERVICE = "template"; // a trailing comment is no site
        }
        """;

    @Test
    void the_copy_carries_the_base_package_in_its_declarations_and_the_name_at_the_site_and_nothing_else() {
        assertThat(MEMORY.toCopy(CANONICAL)).isEqualTo(COPY);
    }

    @Test
    void the_reversal_takes_a_copy_back_to_the_canonical_text() {
        assertThat(MEMORY.toCanonical(COPY)).isEqualTo(CANONICAL);
        assertThat(MEMORY.toCanonical(MEMORY.toCopy(CANONICAL))).isEqualTo(CANONICAL);
    }

    @Test
    void the_reversal_leaves_every_other_difference_standing() {
        String otherService = COPY.replace("SERVICE = \"memory\";", "SERVICE = \"worklist\";");
        String otherPackage = COPY.replace("package ai.kumbuka.memory.tenancy;", "package ai.kumbuka.worklist.tenancy;");
        String extraImport = COPY.replace("import java.util.UUID;", "import java.util.UUID;\nimport ai.kumbuka.memory.domain.Entry;");
        String prose = COPY.replace("in prose.", "in prose, changed.");

        assertThat(MEMORY.toCanonical(otherService)).isNotEqualTo(CANONICAL).contains("SERVICE = \"worklist\";");
        assertThat(MEMORY.toCanonical(otherPackage)).isNotEqualTo(CANONICAL).contains("package ai.kumbuka.worklist.tenancy;");
        assertThat(MEMORY.toCanonical(extraImport)).isNotEqualTo(CANONICAL)
            .contains("import ai.kumbuka.template.domain.Entry;");
        assertThat(MEMORY.toCanonical(prose)).isNotEqualTo(CANONICAL);
    }

    @Test
    void line_endings_are_kept_as_they_stand() {
        String crlf = CANONICAL.replace("\n", "\r\n");

        assertThat(MEMORY.toCopy(crlf)).isEqualTo(COPY.replace("\n", "\r\n"));
        assertThat(MEMORY.toCanonical(COPY)).isNotEqualTo(crlf);
        assertThat(MEMORY.toCopy("package ai.kumbuka.template.tenancy;")).isEqualTo("package ai.kumbuka.memory.tenancy;");
    }

    @Test
    void a_base_package_with_the_placeholder_as_its_prefix_is_no_placeholder() {
        ServiceName templates = ServiceName.of("ai.kumbuka.templates", "templates");

        assertThat(templates.toCopy("import ai.kumbuka.template.surface.Count;\n"))
            .isEqualTo("import ai.kumbuka.templates.surface.Count;\n");
        assertThat(templates.toCanonical("import ai.kumbuka.templatesx.surface.Count;\n"))
            .isEqualTo("import ai.kumbuka.templatesx.surface.Count;\n");
    }

    @Test
    void refuses_an_empty_base_package() {
        assertThatThrownBy(() -> ServiceName.of("", "memory"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageStartingWith("the base package is empty");
        assertThatThrownBy(() -> ServiceName.of(null, "memory"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageStartingWith("the base package is empty");
    }

    @Test
    void refuses_a_base_package_outside_ai_kumbuka() {
        for (String outside : new String[] {"com.example.memory", "ai.kumbuka", "ai.kumbuka.", "ai.kumbukax.memory",
            "ai.kumbuka.Memory", "memory"}) {
            assertThatThrownBy(() -> ServiceName.of(outside, "memory"))
                .as(outside)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("is not a package under ai.kumbuka.");
        }
    }

    @Test
    void refuses_a_service_name_that_is_none() {
        assertThatThrownBy(() -> ServiceName.of("ai.kumbuka.memory", "Memory"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("is not a service name");
        assertThatThrownBy(() -> ServiceName.of("ai.kumbuka.memory", ""))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ServiceName.of("ai.kumbuka.memory", "mem\"ory"))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
