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

import javax.xml.parsers.DocumentBuilderFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The proof of the third Surefire execution of this module's POM,
 * {@code kumbuka-guards-packaged}, configured as README.md tells a service to
 * configure it: after package it found the probe of the packaged program in
 * the artefact {@code kumbuka-guards-static}, ran both its tests against the
 * JAR this module packs and against its POMs, and ran nothing else.
 */
class SurefireRanThePackagedProbeTest {

    static final String PROBE = "packaged.TestScopeProbe";

    @Test
    void surefire_ran_the_probe_of_the_packaged_program_green_after_package() throws Exception {
        Path reports = Path.of("target", "surefire-reports-packaged");
        Path report = reports.resolve("TEST-ai.kumbuka.guards.statics." + PROBE + ".xml");
        assertThat(report).as("Surefire ran %s from the artefact and wrote its report", PROBE).exists();
        Element suite = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(report.toFile())
            .getDocumentElement();
        assertThat(Integer.parseInt(suite.getAttribute("tests"))).as("%s ran both its tests", PROBE).isEqualTo(2);
        assertThat(suite.getAttribute("failures") + "/" + suite.getAttribute("errors") + "/"
            + suite.getAttribute("skipped")).as("%s passed against this module", PROBE).isEqualTo("0/0/0");
        try (var files = Files.list(reports)) {
            assertThat(files.map(f -> f.getFileName().toString()).filter(name -> name.startsWith("TEST-")))
                .as("the execution ran the probe of the packaged program and nothing else")
                .containsExactly("TEST-ai.kumbuka.guards.statics." + PROBE + ".xml");
        }
    }
}
