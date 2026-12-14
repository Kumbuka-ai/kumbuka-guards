/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
/**
 * The fixture of the closed module of an edition, the profile {@code edition}:
 * the composition of one community service, which formulates no text for a
 * caller, owns no table and hands out no conflict token. {@code plain} answers
 * with a bare status and reads the injected clock; {@code prose} answers with a
 * sentence in Java; {@code clockless} reads the time past the clock;
 * {@code bundled} carries a message bundle, so the text probes run in full.
 */
package ai.kumbuka.guards.fixtures.closedmodule;
