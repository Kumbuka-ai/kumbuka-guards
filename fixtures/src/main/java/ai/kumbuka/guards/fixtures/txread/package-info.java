/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
/**
 * The fixture of {@code TransactionalReadArchitectureProbe}: {@code bad} plants a
 * public method without a transaction in a bound class that holds an entity
 * manager; a bound class without one and a static method stay unreported.
 */
package ai.kumbuka.guards.fixtures.txread;
