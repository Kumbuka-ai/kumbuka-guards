/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.logaccess.bad.surface;

import org.jboss.logging.Logger;

/** THE PLANTED DEFECT in a facade: a log call that takes an exception. */
public final class PlatformLog {

    private static final Logger LOG = Logger.getLogger(PlatformLog.class);

    public void written() {
        LOG.info("write completed");
    }

    public void failed(RuntimeException failure) {
        LOG.error("write failed", failure);
    }
}
