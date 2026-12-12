/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.templatedrift;

import ai.kumbuka.guards.harness.ProbeOutcome;
import ai.kumbuka.guards.harness.ProbeRunner;
import ai.kumbuka.guards.statics.templates.TemplateDriftProbe;
import ai.kumbuka.guards.templates.CanonicalSources;
import ai.kumbuka.guards.templates.ServiceName;
import ai.kumbuka.guards.templates.TemplateSync;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The red proof of {@link TemplateDriftProbe}: red against a missing copy, a
 * copy changed in one line, a copy changed in nothing but a trailing space,
 * and a named site that names another service; red against a declared
 * departure for a class of the tenancy template, which C19.1 closes; green
 * against the copies the sync tool writes, beside a class of the service's
 * own in {@code tenancy}, which is a note and no finding.
 */
class TemplateDriftRedProofTest {

    private static final String PROFILES = "ai/kumbuka/guards/fixtures/templatedrift/";
    private static final String BASE = "ai.kumbuka.guards.fixtures.templatedrift";
    private static final ServiceName FIXTURE = ServiceName.of(BASE, "fixture");

    @Test
    void the_probe_is_green_against_the_copies_the_sync_tool_writes() throws IOException {
        Path tree = tree("clean");
        Files.writeString(tree.resolve("ai/kumbuka/guards/fixtures/templatedrift/tenancy/OwnHelper.java"),
            "package ai.kumbuka.guards.fixtures.templatedrift.tenancy;\n\nfinal class OwnHelper {\n}\n");

        ProbeOutcome outcome = ProbeRunner.run(TemplateDriftProbe.class, PROFILES + "clean.yaml");

        assertThat(outcome.messages()).isEmpty();
        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.PASSED);
        assertThat(outcome.testsRun()).isEqualTo(1);
    }

    @Test
    void the_probe_is_red_against_a_missing_copy() throws IOException {
        Path tree = tree("missing");
        Files.delete(tree.resolve("ai/kumbuka/guards/fixtures/templatedrift/tenancy/TenantRequestFilter.java"));

        ProbeOutcome outcome = ProbeRunner.run(TemplateDriftProbe.class, PROFILES + "missing.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("TemplateDriftProbe (C19.1) against fixture: every copy of a canonical source is present")
            .contains("  - " + BASE + ".tenancy.TenantRequestFilter: missing: the copy of "
                + "canonical/tenancy/tenancy/TenantRequestFilter.java belongs at target/templatedrift/missing/"
                + "ai/kumbuka/guards/fixtures/templatedrift/tenancy/TenantRequestFilter.java")
            .doesNotContain(".tenancy.TenantBound:");
    }

    @Test
    void the_probe_is_red_against_a_copy_changed_in_one_line() throws IOException {
        Path copy = tree("changed").resolve("ai/kumbuka/guards/fixtures/templatedrift/tenancy/TenantDatabaseBinding.java");
        String text = Files.readString(copy);
        assertThat(text).contains("SELECT set_config('app.tenant_id', :v, true)");
        Files.writeString(copy, text.replace("SELECT set_config('app.tenant_id', :v, true)",
            "SELECT set_config('app.tenant_id', :v, false)"));
        int line = lineOf(text, "SELECT set_config('app.tenant_id', :v, true)");

        ProbeOutcome outcome = ProbeRunner.run(TemplateDriftProbe.class, PROFILES + "changed.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("  - " + BASE + ".tenancy.TenantDatabaseBinding: differs from "
                + "canonical/tenancy/tenancy/TenantDatabaseBinding.java at target/templatedrift/changed/"
                + "ai/kumbuka/guards/fixtures/templatedrift/tenancy/TenantDatabaseBinding.java, first at line " + line
                + ": expected '        em.createNativeQuery(\"SELECT set_config('app.tenant_id', :v, true)\")', "
                + "found '        em.createNativeQuery(\"SELECT set_config('app.tenant_id', :v, false)\")'");
    }

    @Test
    void the_probe_is_red_against_a_copy_changed_in_nothing_but_a_trailing_space() throws IOException {
        Path copy = tree("whitespace").resolve("ai/kumbuka/guards/fixtures/templatedrift/surface/Count.java");
        String text = Files.readString(copy);
        Files.writeString(copy, text.replace("public final class Count {\n", "public final class Count { \n"));

        ProbeOutcome outcome = ProbeRunner.run(TemplateDriftProbe.class, PROFILES + "whitespace.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("  - " + BASE + ".surface.Count: differs from canonical/logging/surface/Count.java")
            .contains(": expected 'public final class Count {', found 'public final class Count { '");
    }

    @Test
    void the_probe_is_red_against_a_named_site_that_names_another_service() throws IOException {
        Path copy = tree("site").resolve("ai/kumbuka/guards/fixtures/templatedrift/tenancy/TenancyConfigurationGuard.java");
        String text = Files.readString(copy);
        assertThat(text).contains("    public static final String SERVICE = \"fixture\";\n");
        Files.writeString(copy, text.replace("    public static final String SERVICE = \"fixture\";\n",
            "    public static final String SERVICE = \"memory\";\n"));

        ProbeOutcome outcome = ProbeRunner.run(TemplateDriftProbe.class, PROFILES + "site.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("  - " + BASE + ".tenancy.TenancyConfigurationGuard: differs from "
                + "canonical/tenancy/tenancy/TenancyConfigurationGuard.java")
            .contains(": expected '    public static final String SERVICE = \"fixture\";', "
                + "found '    public static final String SERVICE = \"memory\";'");
    }

    @Test
    void the_probe_admits_no_declared_departure_for_a_class_of_the_tenancy_template() throws IOException {
        tree("clean");

        ProbeOutcome outcome = ProbeRunner.run(TemplateDriftProbe.class, PROFILES + "clean-declared.yaml");

        assertThat(outcome.verdict()).isEqualTo(ProbeOutcome.Verdict.FAILED);
        assertThat(outcome.messages()).singleElement().asString()
            .contains("TemplateDriftProbe admits no declared departure, because C19.1 holds for every service alike")
            .contains("  - " + BASE + ".tenancy.TenantRequestFilter");
    }

    /** The tree of {@code name}, written afresh with the sync tool. */
    private static Path tree(String name) throws IOException {
        Path root = Path.of("target", "templatedrift", name);
        if (Files.exists(root)) {
            try (Stream<Path> files = Files.walk(root)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(file);
                }
            }
        }
        Files.createDirectories(root);
        TemplateSync.sync(FIXTURE, root, CanonicalSources.load());
        return root;
    }

    private static int lineOf(String text, String needle) {
        String[] lines = text.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].contains(needle)) {
                return i + 1;
            }
        }
        throw new AssertionError(needle + " is not in the copy");
    }
}
