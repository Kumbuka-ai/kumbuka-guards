/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.tenancy;

import org.jboss.logging.Logger;

/** The log facade of tenancy (C13.1). */
public final class TenancyLog {

    private static final Logger LOG = Logger.getLogger(TenancyLog.class);

    public void bound(TenantId tenant) {
        LOG.debugf("tenant bound: %s", tenant);
    }
}
