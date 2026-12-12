/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.refusalcatch.bad.surface;

import ai.kumbuka.guards.fixtures.refusalcatch.bad.domain.FixtureException;

import java.io.IOException;
import java.io.UncheckedIOException;

/** A class in the middle that catches refusals. */
public class Router {
    // A comment is no catch: catch (Throwable never)
    private final String text = "catch (Throwable inALiteral)";

    public String route(Runnable call) {
        try {
            call.run();
            read();
            return text;
        } catch (FixtureException refused) {
            return "refused";
        } catch (IllegalArgumentException | SurfaceException mixed) {
            return "mixed";
        } catch (IOException unrelated) {
            throw new UncheckedIOException(unrelated);
        } catch (RuntimeException failure) {
            return "failed";
        }
    }

    private void read() throws IOException {
    }
}
