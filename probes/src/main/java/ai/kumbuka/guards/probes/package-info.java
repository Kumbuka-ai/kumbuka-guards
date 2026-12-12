/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
/**
 * The mechanism of the black-box conformance probes: the settings a probe
 * reads from the guard profile ({@link ai.kumbuka.guards.probes.ServiceSettings}),
 * the probe fixture a service carries ({@link ai.kumbuka.guards.probes.ProbeFixtures}),
 * the identities of the kit realm ({@link ai.kumbuka.guards.probes.KitRealm}), the
 * containers ({@link ai.kumbuka.guards.probes.KitContainers},
 * {@link ai.kumbuka.guards.probes.Environments}) and the caller that drives the
 * running image over REST and MCP. The probes are in the subpackage
 * {@code wire}; no class of this package is a probe.
 */
package ai.kumbuka.guards.probes;
