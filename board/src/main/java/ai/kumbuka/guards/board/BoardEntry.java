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
 * <p>Serialised to JSON with the profile in its profile spelling
 * ({@code "service"}, see {@link ProfileKind#yamlName()}) and the probes in the
 * order given.
 *
 * @param repository    the repository, as {@code owner/name}
 * @param kitVersion    the version of the kit the repository pins
 * @param profile       the profile the repository declares
 * @param failingProbes the simple class names of the probes that do not pass
 */
public record BoardEntry(
        @JsonProperty("repository") String repository,
        @JsonProperty("kitVersion") String kitVersion,
        @JsonProperty("profile") ProfileKind profile,
        @JsonProperty("failingProbes") List<String> failingProbes) {

    public BoardEntry {
        Objects.requireNonNull(repository, "repository");
        Objects.requireNonNull(kitVersion, "kitVersion");
        Objects.requireNonNull(profile, "profile");
        failingProbes = List.copyOf(failingProbes);
    }
}
