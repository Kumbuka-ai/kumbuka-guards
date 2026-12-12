/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.logaccess.good.tenancy;

import org.jboss.logging.Logger;

/** The tenancy facade: the one class of tenancy that writes a line. */
public final class TenancyLog {

    private static final Logger LOG = Logger.getLogger(TenancyLog.class);

    public void bound() {
        LOG.debug("tenant bound");
    }
}
