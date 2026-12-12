/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
/**
 * The fixture of {@code ClockUsageProbe}: {@code bad} reads the time past the
 * injected clock and leaves a default and a trigger on its token column;
 * {@code good} reads the injected clock and drops both again.
 */
package ai.kumbuka.guards.fixtures.clock;
