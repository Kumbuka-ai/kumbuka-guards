/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.refusalcatch.good.surface;

import java.io.IOException;
import java.io.UncheckedIOException;

/** A class in the middle that catches only what it means. */
public class Router {
    public String route() {
        try {
            read();
            return "ok";
        } catch (IOException unrelated) {
            throw new UncheckedIOException(unrelated);
        }
    }

    private void read() throws IOException {
    }
}
