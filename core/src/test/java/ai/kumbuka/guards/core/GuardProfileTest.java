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
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** A probe finds its own declared exceptions and settings, and the profile cannot be changed. */
class GuardProfileTest {

    private final GuardProfile profile = GuardProfiles.load();

    @Test
    void finds_the_exception_for_a_guard_and_target() {
        assertThat(profile.exceptionFor("NativeSqlProbe", "ai.kumbuka.memory.repository.RelationRepository"))
            .map(DeclaredException::reason)
            .contains("The recursive relation walk has no JPQL form.");
    }

    @Test
    void finds_no_exception_for_another_guard_or_target() {
        assertThat(profile.exceptionFor("ClockUsageProbe", "ai.kumbuka.memory.repository.EntryRepository")).isEmpty();
        assertThat(profile.exceptionFor("NativeSqlProbe", "ai.kumbuka.memory.domain.Entry")).isEmpty();
    }

    @Test
    void lists_every_exception_of_one_guard_in_profile_order() {
        assertThat(profile.exceptionsFor("NativeSqlProbe")).extracting(DeclaredException::target).containsExactly(
            "ai.kumbuka.memory.repository.EntryRepository", "ai.kumbuka.memory.repository.RelationRepository");
        assertThat(profile.exceptionsFor("NamingProbe")).isEmpty();
    }

    @Test
    void returns_the_settings_of_one_guard_and_none_for_another() {
        assertThat(profile.settingsFor("NativeSqlProbe"))
            .containsEntry("allowed", "EntryRepository.search, RelationRepository.walk");
        assertThat(profile.settingsFor("NamingProbe")).isEmpty();
    }

    @Test
    void copies_what_it_is_built_from() {
        List<DeclaredException> exceptions = new ArrayList<>(List.of(new DeclaredException("A", "b", "c")));
        GuardProfile built = new GuardProfile(ProfileKind.ROUTER, "router", "ai.kumbuka.router", exceptions, Map.of());
        exceptions.clear();

        assertThat(built.exceptions()).hasSize(1);
        assertThatThrownBy(() -> built.exceptions().add(new DeclaredException("D", "e", "f")))
            .isInstanceOf(UnsupportedOperationException.class);
    }
}
