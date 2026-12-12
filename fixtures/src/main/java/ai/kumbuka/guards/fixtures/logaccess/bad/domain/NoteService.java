/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.logaccess.bad.domain;

import org.jboss.logging.Logger;

/** THE PLANTED DEFECT: a class past the facades that calls the logger and prints to the console. */
public final class NoteService {

    public void log() {
        Logger.getLogger(NoteService.class).info("planted");
    }

    public void print() {
        System.out.println("printed past the facades");
    }
}
