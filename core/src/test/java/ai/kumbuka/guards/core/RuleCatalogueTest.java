/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The catalogue by the rules of the contract stands for the kit: one row per
 * rule of the contract, every probe it names built and bound by one of the
 * row's profiles, every built probe in a row or in the list of probes without
 * a rule of the contract, every status with the columns it needs.
 */
class RuleCatalogueTest {

    /**
     * The rules of the tables of {@code code-conventions/service-contract.md} at
     * platform-specs fed916d, per section the number of its last rule, counted
     * from the contract and not from the catalogue.
     */
    private static final Map<String, Integer> CONTRACT_TABLES = new LinkedHashMap<>();

    /** The rules below a table that name a guard, at the same commit: the cases of C8.7. */
    private static final List<String> CONTRACT_CASES = List.of(
        "C8.7/permission-before-object-rules", "C8.7/permission-before-process-rule", "C8.7/data-members");

    static {
        int[] last = {6, 4, 5, 8, 8, 5, 8, 8, 3, 6, 2, 5, 3, 5, 6, 2, 3, 3, 4, 1, 2, 5, 3, 1, 2, 3, 2, 2, 4};
        for (int section = 1; section <= last.length; section++) {
            CONTRACT_TABLES.put(String.valueOf(section), last[section - 1]);
        }
    }

    private static final String HEADER = RuleCatalogue.HEADER + "\n";
    private static final String PREAMBLE = "@contract\tplatform-specs 0000000\tcode-conventions/service-contract.md\n"
        + "@section\t20\tTime\n@section\t22\tTests\n" + HEADER;

    @Test
    void the_catalogue_stands_for_the_probes_the_kit_builds_and_the_manifests() {
        assertThat(RuleCatalogue.violations(RuleCatalogue.load(), RuleCatalogue.kitProbes(), BuiltProbes.simpleNames(),
                ProfileManifest.all()))
            .isEmpty();
    }

    @Test
    void the_catalogue_has_one_row_per_rule_of_the_contract_and_names_the_contract_it_is_written_against() {
        RuleCatalogue catalogue = RuleCatalogue.load();
        List<String> expected = new ArrayList<>();
        CONTRACT_TABLES.forEach((section, last) -> {
            for (int n = 1; n <= last; n++) {
                expected.add("C" + section + "." + n);
            }
        });
        expected.addAll(CONTRACT_CASES);

        assertThat(catalogue.rules().stream().filter(RuleCatalogue.Rule::ofTheContract).map(RuleCatalogue.Rule::id))
            .containsExactlyInAnyOrderElementsOf(expected);
        assertThat(catalogue.contract())
            .isEqualTo("platform-specs fed916d1df9ddbb2afaa3b3ae9920a5de273a4a9 code-conventions/service-contract.md");
        assertThat(catalogue.sectionOrder()).hasSize(CONTRACT_TABLES.size() + 1).endsWith(RuleCatalogue.NODES);
    }

    @Test
    void the_check_reports_a_probe_the_kit_does_not_build() {
        RuleCatalogue catalogue = RuleCatalogue.parse(PREAMBLE
            + "C20.1\tClockUsageTest\tprobed\tClockUsageProbe, PlantedAbsentProbe\t\tservice\t\n");

        assertThat(RuleCatalogue.violations(catalogue, List.of(), List.of("ClockUsageProbe"), manifests()))
            .as("RED STATE, observed: a row naming a probe the kit does not build is reported")
            .containsExactly("C20.1 (line 5) names PlantedAbsentProbe, which is no probe the kit builds");
    }

    @Test
    void the_check_reports_a_built_probe_in_no_row() {
        RuleCatalogue catalogue = RuleCatalogue.parse(PREAMBLE
            + "C20.1\tClockUsageTest\tprobed\tClockUsageProbe\t\tservice\t\n");

        assertThat(RuleCatalogue.violations(catalogue, List.of(), List.of("ClockUsageProbe", "TestTaxonomyProbe"),
                manifests()))
            .as("RED STATE, observed: a built probe that stands in no row and in no list is reported")
            .singleElement().asString().startsWith("TestTaxonomyProbe is built and stands in no row of the catalogue");
        assertThat(RuleCatalogue.violations(catalogue,
                RuleCatalogue.parseKitProbes(RuleCatalogue.KIT_PROBES_HEADER + "\nTestTaxonomyProbe\tADR-0027/C9\tplanted\n"),
                List.of("ClockUsageProbe", "TestTaxonomyProbe"), manifests()))
            .as("the same probe, in the list of probes without a rule of the contract").isEmpty();
    }

    @Test
    void the_check_reports_a_probed_rule_without_a_probe() {
        RuleCatalogue catalogue = RuleCatalogue.parse(PREAMBLE
            + "C20.1\tClockUsageTest\tprobed\tClockUsageProbe\t\tservice\t\n"
            + "C22.4\tRedStateAnnotationTest\tprobed\t\t\tservice\t\n");

        assertThat(RuleCatalogue.violations(catalogue, List.of(), List.of("ClockUsageProbe"), manifests()))
            .as("RED STATE, observed: a rule marked probed that names no probe is reported")
            .containsExactly("C22.4 (line 6) is probed and names no probe");
    }

    @Test
    void the_check_reports_a_rule_twice() {
        RuleCatalogue catalogue = RuleCatalogue.parse(PREAMBLE
            + "C20.1\tClockUsageTest\tprobed\tClockUsageProbe\t\tservice\t\n"
            + "C20.1\tClockUsageTest\tto-build\t\tClockUsageProbe\tservice\t\n");

        assertThat(RuleCatalogue.violations(catalogue, List.of(), List.of("ClockUsageProbe"), manifests()))
            .as("RED STATE, observed: a rule that stands twice is reported, and a planned probe the kit builds")
            .containsExactly("C20.1 (line 6) stands twice",
                "C20.1 (line 6) plans ClockUsageProbe, which the kit builds already; name it under probes");
    }

    @Test
    void the_check_reports_a_status_its_columns_contradict() {
        RuleCatalogue catalogue = RuleCatalogue.parse(PREAMBLE
            + "C20.1\tClockUsageTest\tprobed\tClockUsageProbe\t\tservice, router\t\n"
            + "C22.1\tTestTaxonomyTest\tpartial\tClockUsageProbe\t\tservice\t\n"
            + "C22.2\tTestTaxonomyTest\tto-build\tClockUsageProbe\t\tservice\t\n"
            + "C22.3\tTestTaxonomyTest\treview\t\t\tservice\t\n");

        assertThat(RuleCatalogue.violations(catalogue, List.of(), List.of("ClockUsageProbe"), manifests()))
            .containsExactly(
                "C20.1 (line 5) is probed for the profile router, which binds none of [ClockUsageProbe]; the rule is partial",
                "C22.1 (line 6) is partial and its remark names no missing part",
                "C22.2 (line 7) is to-build and names probes [ClockUsageProbe]; it is partial",
                "C22.2 (line 7) is to-build and plans no probe",
                "C22.3 (line 8) is review and its remark gives no reason");
    }

    @Test
    void the_check_reports_a_probe_none_of_the_rows_profiles_binds() {
        RuleCatalogue catalogue = RuleCatalogue.parse(PREAMBLE
            + "C20.1\tClockUsageTest\tpartial\tClockUsageProbe\t\trouter\tthe router alone\n");

        assertThat(RuleCatalogue.violations(catalogue, List.of(), List.of("ClockUsageProbe"), manifests()))
            .containsExactly("C20.1 (line 5) names ClockUsageProbe, which none of its profiles router binds");
    }

    @Test
    void a_catalogue_is_refused_where_a_row_cannot_be_read() {
        assertThatThrownBy(() -> RuleCatalogue.parse(PREAMBLE + "C20.1\tg\tdone\t\t\tservice\tr\n"))
            .hasMessageContaining("'done' is no status");
        assertThatThrownBy(() -> RuleCatalogue.parse(PREAMBLE + "Rule 20\tg\tprobed\t\t\tservice\tr\n"))
            .hasMessageContaining("is no rule");
        assertThatThrownBy(() -> RuleCatalogue.parse(PREAMBLE + "C20.1\tg\tprobed\tClockUsageTest\t\tservice\tr\n"))
            .hasMessageContaining("is no simple class name ending in Probe");
        assertThatThrownBy(() -> RuleCatalogue.parse(PREAMBLE + "C20.1\tg\tprobed\t\t\t\tr\n"))
            .hasMessageContaining("binds no profile");
        assertThatThrownBy(() -> RuleCatalogue.parse(HEADER + "C20.1\tg\tprobed\t\t\tservice\tr\n"))
            .hasMessageContaining("names no @contract");
        assertThatThrownBy(() -> RuleCatalogue.parse(PREAMBLE + "C20.1\tg\tprobed\n"))
            .hasMessageContaining("has 3 cells where the header has 7");
    }

    private static Map<ProfileKind, ProfileManifest> manifests() {
        Map<ProfileKind, ProfileManifest> manifests = new EnumMap<>(ProfileKind.class);
        manifests.put(ProfileKind.SERVICE, ProfileManifest.parse(ProfileKind.SERVICE, ProfileManifest.HEADER
            + "\ntime.ClockUsageProbe\tevery\t\ntests.TestTaxonomyProbe\tevery\t\n"));
        manifests.put(ProfileKind.ROUTER, ProfileManifest.parse(ProfileKind.ROUTER, ProfileManifest.HEADER + "\n"));
        manifests.put(ProfileKind.EDITION, ProfileManifest.parse(ProfileKind.EDITION, ProfileManifest.HEADER + "\n"));
        return manifests;
    }
}
