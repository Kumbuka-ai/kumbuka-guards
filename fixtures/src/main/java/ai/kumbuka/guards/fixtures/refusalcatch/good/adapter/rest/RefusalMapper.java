/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.refusalcatch.good.adapter.rest;

import ai.kumbuka.guards.fixtures.refusalcatch.good.domain.FixtureException;

/** The edge of REST: it may catch a refusal. */
public class RefusalMapper {
    public String map(Runnable call) {
        try {
            call.run();
            return "ok";
        } catch (FixtureException refused) {
            return "refused";
        } catch (RuntimeException failure) {
            return "failed";
        }
    }
}
