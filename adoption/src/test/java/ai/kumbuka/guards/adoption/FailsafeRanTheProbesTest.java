/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption;

import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.w3c.dom.Element;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The proof of the mechanism a service runs the black-box probes by: the
 * Failsafe execution {@code kumbuka-guards-probes} of this module's POM,
 * configured as README.md tells a service to configure it, found every probe
 * in the artefact {@code kumbuka-guards-probes} and ran it green against the
 * image this module's profile names, and nothing else of the artefact. It runs
 * after them, in post-integration-test, and reads the reports they left.
 *
 * <p>The list of probes is written here, not read from the artefact: a list
 * read from what ran would agree with it whatever ran. Where no Docker is
 * reachable the probes stand down, and so does this test, with its named
 * condition; the CI of the kit has Docker, and there a skipped probe fails it.
 */
@Testcontainers(disabledWithoutDocker = true)
class FailsafeRanTheProbesTest {

    static final String PACKAGE = "ai.kumbuka.guards.probes.";

    static final List<String> PROBES = List.of(
        "wire.CheckOrderConformanceProbe", "wire.IdempotencyProbe", "wire.NotFoundIdentityProbe",
        "wire.NullIsAbsentProbe", "wire.RequestIdProbe", "wire.SerialisationProbe", "wire.McpProtocolProbe",
        "wire.ConflictTokenProbe", "wire.SurfaceHeaderProbe", "wire.DeclarationAccessProbe",
        "wire.HealthAndWhoamiProbe", "wire.AnswerShapeConformanceProbe", "wire.UnexpectedFailureProbe",
        "wire.UnknownArgumentProbe",
        "isolation.ScopeIsolationProbe", "isolation.ForeignTenantCursorProbe", "isolation.RowLevelSecurityProbe",
        "isolation.FailClosedProbe", "isolation.TenancyCompletenessProbe", "isolation.ServiceRoleConformanceProbe",
        "isolation.ServiceRolePrivilegeProbe", "isolation.MissingGrantProbe",
        "isolation.ServiceRoleAttributeGuardProbe", "isolation.MigratorAttributeProbe", "isolation.ColdStartProbe",
        "isolation.MigrationCallbackWitnessProbe", "isolation.PermissionBeforeLockProbe",
        "isolation.ReadOnlySurfaceHeaderProbe", "isolation.PermissionRefusalProbe");

    /** The probes with more than one test, and how many; the probe fixture names a remove, so none is aborted. */
    static final Map<String, Integer> TESTS = Map.of("wire.IdempotencyProbe", 2);

    @Test
    void failsafe_found_every_black_box_probe_in_the_artefact_and_ran_it_green_against_the_image() throws Exception {
        Path reports = Path.of("target", "failsafe-reports");
        for (String probe : PROBES) {
            Path report = reports.resolve("TEST-" + PACKAGE + probe + ".xml");
            assertThat(report).as("Failsafe ran %s from the artefact and wrote its report", probe).exists();
            Element suite = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(report.toFile())
                .getDocumentElement();
            assertThat(Integer.parseInt(suite.getAttribute("tests"))).as("%s ran its tests", probe)
                .isEqualTo(TESTS.getOrDefault(probe, 1));
            assertThat(suite.getAttribute("failures") + "/" + suite.getAttribute("errors") + "/"
                + suite.getAttribute("skipped")).as("%s passed against the image of this module", probe)
                .isEqualTo("0/0/0");
        }
    }

    @Test
    void the_scan_ran_no_class_of_the_artefact_that_is_no_probe() throws Exception {
        try (var files = Files.list(Path.of("target", "failsafe-reports"))) {
            assertThat(files.map(f -> f.getFileName().toString())
                    .filter(name -> name.startsWith("TEST-" + PACKAGE))
                    .map(name -> name.substring(("TEST-" + PACKAGE).length(), name.length() - 4)))
                .as("the include pattern takes the probes and nothing else of the artefact")
                .containsExactlyInAnyOrderElementsOf(PROBES);
        }
    }
}
