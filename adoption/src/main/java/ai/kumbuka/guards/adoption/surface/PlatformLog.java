/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.adoption.surface;

import org.jboss.logging.Logger;

/** The log facade of surface and adapter (C13.1): constant messages, typed parameters. */
public final class PlatformLog {

    private static final Logger LOG = Logger.getLogger(PlatformLog.class);

    public void written(VerbName verb) {
        LOG.infof("write completed: %s", verb);
    }
}
