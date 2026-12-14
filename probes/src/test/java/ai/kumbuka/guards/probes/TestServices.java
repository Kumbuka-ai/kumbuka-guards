/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import ai.kumbuka.guards.core.GuardProfile;

import java.net.URI;
import java.util.function.Supplier;

/**
 * A {@link ServiceUnderTest} for the unit tests of a probe, at an address the
 * test serves itself: the tokens are requested from the same address, and the
 * service is isolated, so the probe may stop its database.
 */
public final class TestServices {

    private TestServices() {
    }

    /** An isolated service at {@code base}, whose tokens {@code base} issues as well. */
    public static ServiceUnderTest isolated(GuardProfile profile, ProbeFixture fixture, URI base,
                                            Supplier<String> logs, Runnable stopDatabase) {
        return new ServiceUnderTest(profile, fixture, base, new Tokens(base.toString()), logs, stopDatabase, null,
            null, null);
    }
}
