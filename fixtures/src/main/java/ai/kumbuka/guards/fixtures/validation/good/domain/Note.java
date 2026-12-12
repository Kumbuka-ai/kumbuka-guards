/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.validation.good.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** An entity without constraints; a comment naming @NotBlank is no constraint. */
@Entity
public class Note {

    @Id
    Long id;

    String title;
}
