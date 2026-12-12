/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
/**
 * The fixture of {@code PermissionConformanceProbe}: a gate and a role source
 * per case, and the stand-ins of the binding's permission classes beside them.
 * {@code bad} plants a method without the annotation, another permission than
 * its row, two permissions, a permission of another service, a check bound to
 * no scope and a row without a method; its role source grants short, grants
 * over, grants to a role that must hold nothing, and maps a stray role.
 */
package ai.kumbuka.guards.fixtures.permissions;
