/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.surface;

import ai.kumbuka.guards.adoption.CounterProbe;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** A counter-probe: the codes of the catalogue, written here and compared by name. */
@CounterProbe
class RefusalCatalogueTest {

    @Test
    void the_catalogue_carries_the_codes_of_the_contract() throws ClassNotFoundException {
        Class<?> catalogue = Class.forName("ai.kumbuka.guards.adoption.surface.RefusalCode");
        List<String> codes = Arrays.stream(catalogue.getEnumConstants()).map(String::valueOf).toList();

        assertThat(codes).as("the shared codes this service answers with").contains("NOT_FOUND",
            "UNEXPECTED_FAILURE");
    }
}
