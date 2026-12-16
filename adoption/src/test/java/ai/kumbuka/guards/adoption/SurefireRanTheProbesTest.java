/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The proof of the mechanism a service adopts the kit by: the two Surefire
 * executions of this module's POM, configured as README.md tells a service to
 * configure them, found every probe in the artefact {@code
 * kumbuka-guards-static} and ran it against this module's profile,
 * {@code src/test/resources/kumbuka-guards.yaml}. Both run before this test,
 * and each probe left its report; a probe that was not found has none.
 *
 * <p>The list of probes is written here, not read from the artefact: a list
 * read from what ran would agree with it whatever ran.
 */
class SurefireRanTheProbesTest {

    static final List<String> PROBES = List.of(
        "time.ClockUsageProbe", "tests.CounterProbeIndependenceProbe", "declaration.DeclarationShapeProbe",
        "layers.LockedReadRefreshProbe", "logging.LogConfigProbe", "logging.LogFacadeAccessProbe",
        "logging.LogFacadeTypeProbe", "texts.MessageBundleProbe", "texts.MessagePlaceholderTypeProbe",
        "migrations.MigrationNamingProbe", "layers.NamingConventionProbe", "layers.PackageDirectionProbe",
        "layers.PackageStructureProbe", "layers.PayloadShapeProbe", "layers.PersistenceBoundaryProbe",
        "texts.PositivePhrasingLintProbe", "tests.RedStateAnnotationProbe", "refusals.RefusalReasonFormProbe",
        "tests.TestTaxonomyProbe", "declaration.ToolNameProbe", "layers.ValidationPlacementProbe",
        // The second build order of the static stage.
        "layers.EntryPathProbe", "layers.SharedClassNamesProbe", "refusals.RefusalTypeProbe",
        "refusals.RefusalCatchProbe", "refusals.UnmintedReferenceProbe", "refusals.RefusalCoverageProbe",
        "permissions.PermissionConformanceProbe", "tenancy.RawSqlArchitectureProbe",
        "tenancy.TransactionalReadArchitectureProbe", "configuration.TenancyConfigurationGuardProbe",
        "configuration.IdentityConfigurationGuardProbe", "surface.VerbSurfaceConformanceProbe",
        "edition.EnterpriseCatalogueAbsenceProbe", "declaration.VocabularyFormProbe",
        "declaration.ToolSchemaProjectionProbe", "declaration.SurfaceDeclarationGuardProbe",
        "declaration.RefusalCatalogueGuardProbe",
        // The first build order of the template stage: the copies of the canonical sources, written by the sync tool.
        "templates.TemplateDriftProbe",
        // The second build order of the template stage: the shared code table and the copy check. The probe of the
        // packaged program runs after package, in an execution of its own (SurefireRanThePackagedProbeTest).
        "refusals.SharedCodeTableProbe", "kit.CopiedProbeProbe");

    /**
     * The probes with more than one test, and how many. The two conditional
     * probes run with their condition set (the profile switches the
     * administration surface on, names a role source, and is a service), so
     * none of their tests is skipped: a skipped test is counted below and
     * fails the comparison.
     */
    static final Map<String, Integer> TESTS = Map.of("permissions.PermissionConformanceProbe", 2);

    @Test
    void surefire_found_every_probe_in_the_artefact_and_ran_it_green_against_the_profile() throws Exception {
        Path reports = Path.of("target", "surefire-reports");
        for (String probe : PROBES) {
            Path report = reports.resolve("TEST-ai.kumbuka.guards.statics." + probe + ".xml");
            assertThat(report).as("Surefire ran %s from the artefact and wrote its report", probe).exists();
            Element suite = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(report.toFile())
                .getDocumentElement();
            assertThat(Integer.parseInt(suite.getAttribute("tests"))).as("%s ran its tests", probe)
                .isEqualTo(TESTS.getOrDefault(probe, 1));
            assertThat(suite.getAttribute("failures") + "/" + suite.getAttribute("errors") + "/"
                + suite.getAttribute("skipped")).as("%s passed against the profile of this module", probe)
                .isEqualTo("0/0/0");
        }
    }

    @Test
    void the_scan_ran_no_class_of_the_artefact_that_is_no_probe() throws Exception {
        try (var files = Files.list(Path.of("target", "surefire-reports"))) {
            assertThat(files.map(f -> f.getFileName().toString())
                    .filter(name -> name.startsWith("TEST-ai.kumbuka.guards.statics."))
                    .map(name -> name.substring("TEST-ai.kumbuka.guards.statics.".length(), name.length() - 4)))
                .as("the include pattern takes the probes and nothing else of the artefact")
                .containsExactlyInAnyOrderElementsOf(PROBES);
        }
    }
}
