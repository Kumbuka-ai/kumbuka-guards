/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.core;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The main part of CATALOGUE.md is the catalogue by the rules of the
 * contract, rendered from the data the kit carries: it reads as the data
 * stands, and a change of the data that the document does not show is red.
 *
 * <p>To render it after a change of the data, run this test with
 * {@code -Dkumbuka.guards.catalogue.write=true}; it writes the part between
 * the two markers and leaves the rest of the document as it stands.
 */
class CatalogueDocumentTest {

    private static final Path CATALOGUE = Path.of("../CATALOGUE.md");

    @Test
    void the_generated_part_of_the_catalogue_is_the_data_as_it_stands() throws IOException {
        String document = Files.readString(CATALOGUE);
        int begin = document.indexOf(CatalogueDocument.BEGIN);
        int end = document.indexOf(CatalogueDocument.END);
        assertThat(begin).as("CATALOGUE.md carries the opening marker of its generated part").isNotNegative();
        assertThat(end).as("CATALOGUE.md carries the closing marker after the opening one").isGreaterThan(begin);
        String rendered = CatalogueDocument.render(RuleCatalogue.load(), RuleCatalogue.kitProbes(), ProfileManifest.all());
        String standing = document.substring(begin, end + CatalogueDocument.END.length() + 1);

        if (Boolean.getBoolean("kumbuka.guards.catalogue.write") && !standing.equals(rendered)) {
            Files.writeString(CATALOGUE, document.substring(0, begin) + rendered
                + document.substring(end + CatalogueDocument.END.length() + 1));
            return;
        }
        assertThat(standing)
            .as("the generated part of CATALOGUE.md follows rules.tsv, kit-probes.tsv and the manifests; render it "
                + "with -Dkumbuka.guards.catalogue.write=true")
            .isEqualTo(rendered);
    }

    @Test
    void the_rendering_shows_a_change_of_the_data() {
        RuleCatalogue catalogue = RuleCatalogue.load();
        String rendered = CatalogueDocument.render(catalogue, RuleCatalogue.kitProbes(), ProfileManifest.all());
        RuleCatalogue changed = RuleCatalogue.parse(
            "@contract\t" + catalogue.contract().replace(" service-contract", "\tservice-contract") + "\n"
            + "@section\t20\tTime\n" + RuleCatalogue.HEADER + "\n"
            + "C20.1\tClockUsageTest\tto-build\t\tClockUsageProbe\tservice\tplanted\n");

        assertThat(CatalogueDocument.render(changed, RuleCatalogue.kitProbes(), ProfileManifest.all()))
            .as("RED STATE, observed: a catalogue that differs from the data renders differently")
            .isNotEqualTo(rendered)
            .contains("| C20.1 | `to-build` |  | `ClockUsageProbe` | service | ClockUsageTest | planted |");
        assertThat(rendered).contains("| C20.1 | `probed` | `ClockUsageProbe` |  | service, edition |")
            .contains("| `service` | ");
    }
}
