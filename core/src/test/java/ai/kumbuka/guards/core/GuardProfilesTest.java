/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.core;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The loader reads a sound profile and refuses each defect with the resource and the field. */
class GuardProfilesTest {

    @Test
    void reads_the_default_resource_with_its_exceptions_and_settings() {
        GuardProfile profile = GuardProfiles.load();

        assertThat(profile.profile()).isEqualTo(ProfileKind.SERVICE);
        assertThat(profile.service()).isEqualTo("memory");
        assertThat(profile.basePackage()).isEqualTo("ai.kumbuka.memory");
        assertThat(profile.exceptions()).containsExactly(
            new DeclaredException("NativeSqlProbe", "ai.kumbuka.memory.repository.EntryRepository",
                "The full-text search has no JPQL form."),
            new DeclaredException("NativeSqlProbe", "ai.kumbuka.memory.repository.RelationRepository",
                "The recursive relation walk has no JPQL form."),
            new DeclaredException("ClockUsageProbe", "ai.kumbuka.memory.tenancy",
                "The tenancy template is canonical and checked by its own drift guard."));
        assertThat(profile.settings()).isEqualTo(Map.of(
            "NativeSqlProbe", Map.of("allowed", "EntryRepository.search, RelationRepository.walk")));
    }

    @Test
    void reads_a_profile_with_the_required_fields_only() {
        GuardProfile profile = GuardProfiles.load("profiles/minimal.yaml");

        assertThat(profile.profile()).isEqualTo(ProfileKind.EDITION);
        assertThat(profile.service()).isEqualTo("composed-memory");
        assertThat(profile.exceptions()).isEmpty();
        assertThat(profile.settings()).isEmpty();
    }

    @Test
    void refuses_a_missing_resource() {
        assertThatThrownBy(() -> GuardProfiles.load("profiles/absent.yaml"))
            .isInstanceOf(GuardProfileException.class)
            .hasMessage("guard profile 'profiles/absent.yaml': not found on the class path");
    }

    @Test
    void refuses_an_unknown_key() {
        assertThatThrownBy(() -> GuardProfiles.load("profiles/unknown-key.yaml"))
            .isInstanceOf(GuardProfileException.class)
            .hasMessage("guard profile 'profiles/unknown-key.yaml': exemptions: unknown key, "
                + "expected one of basePackage, exceptions, profile, service, settings");
    }

    @Test
    void refuses_an_unknown_key_in_a_declared_exception() {
        assertThatThrownBy(() -> GuardProfiles.load("profiles/unknown-exception-key.yaml"))
            .isInstanceOf(GuardProfileException.class)
            .hasMessage("guard profile 'profiles/unknown-exception-key.yaml': exceptions[0].until: "
                + "unknown key, expected one of guard, reason, target");
    }

    @Test
    void refuses_an_empty_required_field() {
        assertThatThrownBy(() -> GuardProfiles.load("profiles/blank-service.yaml"))
            .isInstanceOf(GuardProfileException.class)
            .hasMessage("guard profile 'profiles/blank-service.yaml': service: required and must not be empty");
    }

    @Test
    void refuses_a_missing_required_field() {
        assertThatThrownBy(() -> GuardProfiles.load("profiles/missing-base-package.yaml"))
            .isInstanceOf(GuardProfileException.class)
            .hasMessage("guard profile 'profiles/missing-base-package.yaml': basePackage: "
                + "required and must not be empty");
    }

    @Test
    void refuses_an_unknown_profile() {
        assertThatThrownBy(() -> GuardProfiles.load("profiles/unknown-profile.yaml"))
            .isInstanceOf(GuardProfileException.class)
            .hasMessage("guard profile 'profiles/unknown-profile.yaml': profile: unknown profile 'gateway', "
                + "expected one of service, router, edition");
    }

    @Test
    void refuses_an_exception_without_a_reason() {
        assertThatThrownBy(() -> GuardProfiles.load("profiles/exception-without-reason.yaml"))
            .isInstanceOf(GuardProfileException.class)
            .hasMessage("guard profile 'profiles/exception-without-reason.yaml': exceptions[1].reason: "
                + "the exception from ClockUsageProbe for ai.kumbuka.memory.tenancy has no reason; "
                + "a departure is declared with its written reason");
    }

    @Test
    void refuses_an_exception_with_a_blank_reason() {
        assertThatThrownBy(() -> GuardProfiles.load("profiles/exception-with-blank-reason.yaml"))
            .isInstanceOf(GuardProfileException.class)
            .hasMessageContaining("exceptions[0].reason: the exception from ClockUsageProbe");
    }

    @Test
    void refuses_a_second_exception_for_the_same_guard_and_target() {
        assertThatThrownBy(() -> GuardProfiles.load("profiles/duplicate-exception.yaml"))
            .isInstanceOf(GuardProfileException.class)
            .hasMessage("guard profile 'profiles/duplicate-exception.yaml': exceptions[2]: duplicate of "
                + "exceptions[0] (guard NativeSqlProbe, target ai.kumbuka.memory.repository.EntryRepository)");
    }

    @Test
    void reads_a_profile_from_a_file_as_from_the_class_path() {
        GuardProfile profile = GuardProfiles.load(Path.of("src/test/resources/profiles/minimal.yaml"));

        assertThat(profile).isEqualTo(GuardProfiles.load("profiles/minimal.yaml"));
    }

    @Test
    void refuses_a_missing_file_and_a_defective_one_naming_the_file() {
        assertThatThrownBy(() -> GuardProfiles.load(Path.of("src/test/resources/profiles/absent.yaml")))
            .isInstanceOf(GuardProfileException.class)
            .hasMessage("guard profile 'src/test/resources/profiles/absent.yaml': no such file");
        assertThatThrownBy(() -> GuardProfiles.load(Path.of("src/test/resources/profiles/unknown-key.yaml")))
            .isInstanceOf(GuardProfileException.class)
            .hasMessageStartingWith("guard profile 'src/test/resources/profiles/unknown-key.yaml': exemptions: unknown key");
    }
}
