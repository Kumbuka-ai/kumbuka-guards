/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
/**
 * The fixture of {@code TestTaxonomyProbe}: test classes under {@code bad} and
 * {@code good} in the test tree of this module, and under {@code chain} and
 * {@code loose} a database started more than one call away from the test, and
 * the same chain ending at no database. The Quarkus test annotations
 * and the Testcontainers class are stand-ins in the test tree, recognised by
 * their simple names as the probe recognises the real ones.
 */
package ai.kumbuka.guards.fixtures.taxonomy;
