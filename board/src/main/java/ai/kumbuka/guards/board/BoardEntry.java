/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.board;

import ai.kumbuka.guards.core.ProfileKind;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Objects;

/**
 * One row of the conformance board.
 *
 * <p>What a consuming build reports about itself ({@link BoardReport}): of the
 * probes its profile binds, those that do not pass -- failed, or not run at
 * all -- and, under a mark of their own, those that were skipped, each with
 * the reason. A probe the profile does not bind is in neither list.
 *
 * <p>Serialised to JSON with the profile in its profile spelling
 * ({@code "service"}, see {@link ProfileKind#yamlName()}) and the probes in the
 * order given.
 *
 * @param repository    the repository, as {@code owner/name}
 * @param kitVersion    the version of the kit the repository pins
 * @param profile       the profile the repository declares
 * @param failingProbes the simple class names of the bound probes that do not pass: failed, or not run
 * @param skippedProbes the bound probes that were skipped, with the reason
 */
public record BoardEntry(
        @JsonProperty("repository") String repository,
        @JsonProperty("kitVersion") String kitVersion,
        @JsonProperty("profile") ProfileKind profile,
        @JsonProperty("failingProbes") List<String> failingProbes,
        @JsonProperty("skippedProbes") List<SkippedProbe> skippedProbes) {

    /**
     * A bound probe that was skipped: its condition did not hold, or what it
     * needs (Docker) was not there.
     *
     * @param probe  the simple class name of the probe
     * @param reason the reason it was skipped, as its report gives it
     */
    public record SkippedProbe(@JsonProperty("probe") String probe, @JsonProperty("reason") String reason) {

        public SkippedProbe {
            Objects.requireNonNull(probe, "probe");
            Objects.requireNonNull(reason, "reason");
        }
    }

    public BoardEntry {
        Objects.requireNonNull(repository, "repository");
        Objects.requireNonNull(kitVersion, "kitVersion");
        Objects.requireNonNull(profile, "profile");
        failingProbes = List.copyOf(failingProbes);
        skippedProbes = skippedProbes == null ? List.of() : List.copyOf(skippedProbes);
    }
}
