/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
/**
 * The conformance board: per repository, the kit version it pins, its profile and
 * the probes that do not pass against it. {@link ai.kumbuka.guards.board.BoardReport}
 * writes the entry of one consuming build from its test reports;
 * {@link ai.kumbuka.guards.board.BoardOverview} gathers the entries of many
 * repositories into one overview.
 */
package ai.kumbuka.guards.board;
