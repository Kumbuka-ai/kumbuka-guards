/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfiles;
import ai.kumbuka.guards.probes.DatabaseSettings;
import ai.kumbuka.guards.probes.ProbeFixture;
import ai.kumbuka.guards.probes.ProbeFixtures;
import ai.kumbuka.guards.probes.ServiceSettings;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The profiles and probe fixtures of the red proofs are read by the kit
 * without Docker, so that a defect in them shows on every build and not only
 * where the red proofs run.
 */
class ProfilesTest {

    @Test
    void every_profile_of_the_red_proofs_is_one_the_kit_reads() throws IOException {
        Path root = Path.of("target", "test-classes");
        List<String> profiles;
        try (Stream<Path> files = Files.walk(root.resolve("profiles"))) {
            profiles = files.filter(f -> f.toString().endsWith(".yaml")).map(f -> root.relativize(f).toString())
                .sorted().toList();
        }
        assertThat(profiles).as("the sound profile, one per planted defect, one declared per probe").hasSize(60);
        for (String resource : profiles) {
            GuardProfile profile = GuardProfiles.load(resource);
            ServiceSettings settings = ServiceSettings.of(profile);
            assertThat(settings.image()).isEqualTo("kumbuka-guards-fixture-service:probe");
            assertThat(settings.environment()).containsKeys("FIXTURE_DB_JDBC_URL", "FIXTURE_DB_USERNAME",
                "FIXTURE_MIGRATOR_USERNAME", "FIXTURE_OIDC_ISSUER", "FIXTURE_OIDC_AUDIENCE", "FIXTURE_TENANT_ID");
            assertThat(DatabaseSettings.of(profile).schemas()).as("the schema the fixture service migrates")
                .containsExactly("fixture");
            assertThat(profile.settingsFor("McpProtocolProbe").get("version")).as("filtered from the POM")
                .doesNotContain("${");
            String defect = profile.settingsFor("Environment").getOrDefault("FIXTURE_DEFECT", "none");
            assertThat(Defect.of(defect)).as("%s plants a defect the service knows", resource).isNotNull();
        }
    }

    @Test
    void every_probe_fixture_is_one_the_kit_reads() {
        ProbeFixture sound = ProbeFixtures.load();
        assertThat(sound.call(ProbeFixture.Role.REMOVE)).isPresent();
        assertThat(sound.scopes().locked()).contains("locked-notes");
        assertThat(sound.database().grants()).containsOnlyKeys("fixture.note", "fixture.idempotency_key",
            "fixture.scope_directory", "fixture.scope_access");
        assertThat(ProbeFixtures.load("kumbuka-guards-probe-without-remove.yaml").call(ProbeFixture.Role.REMOVE))
            .isEmpty();
        assertThat(sound.addresses().unroutedDepth()).isEqualTo(1);
        assertThat(ProbeFixtures.load("kumbuka-guards-probe-unrouted-depth.yaml").addresses().unroutedDepth())
            .isEqualTo(2);
        assertThat(ProbeFixtures.load("kumbuka-guards-probe-exempt-migrator.yaml").database().before())
            .containsExactly("probe/roles-exempt-migrator.sql");
    }
}
