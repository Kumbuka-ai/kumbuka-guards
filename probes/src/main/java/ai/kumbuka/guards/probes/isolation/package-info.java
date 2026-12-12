/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
/**
 * The black-box probes of tenant isolation, row level security, the database
 * roles of the service and its migrations, measured at the service's image and
 * at the database that image migrated at its start; and the probes of the
 * permission cases on the wire.
 *
 * <p>Every class named {@code *Probe} is one probe. A service runs them with
 * the wire probes, in its Failsafe execution {@code kumbuka-guards-probes}, by
 * the include pattern {@code ai/kumbuka/guards/probes/isolation/*Probe.class}.
 */
package ai.kumbuka.guards.probes.isolation;
