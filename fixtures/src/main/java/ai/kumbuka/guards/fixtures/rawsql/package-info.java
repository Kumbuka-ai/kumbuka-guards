/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
/**
 * The fixture of {@code RawSqlArchitectureProbe}: {@code bad} plants native SQL
 * in the domain without a binding, a repository with one statement more than
 * its profile declares, and a repository that fetches a connection without a
 * binding; a statement named in a comment is no statement.
 */
package ai.kumbuka.guards.fixtures.rawsql;
