/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
/**
 * The fixture of {@code TemplateDriftProbe}. Its trees are not kept here: the
 * red proof writes them under {@code target/templatedrift/<case>} with the sync
 * tool of {@code kumbuka-guards-templates}, for this package as the base
 * package and the service {@code fixture}, and then plants each case's defect,
 * so that the sound case is always the canonical sources the kit carries.
 * {@code missing} removes a copy, {@code changed} changes a line of one,
 * {@code whitespace} adds a trailing space to one, {@code site} names another
 * service at the named site.
 */
package ai.kumbuka.guards.fixtures.templatedrift;
