/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A refusal of a call: its code and the members of {@code data} beyond
 * {@code attempted}, which the adapter that answers adds where the route stands.
 */
public final class Refused extends RuntimeException {

    private final Code code;
    private final Map<String, Object> data;
    private final boolean beforeTheRoute;

    private Refused(Code code, Map<String, Object> data, boolean beforeTheRoute) {
        super(code.name(), null, false, false);
        this.code = code;
        this.data = data;
        this.beforeTheRoute = beforeTheRoute;
    }

    /** A refusal that falls once the route stands, with the members of data in the order given. */
    public static Refused of(Code code, Object... namesAndValues) {
        Map<String, Object> data = new LinkedHashMap<>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            data.put((String) namesAndValues[i], namesAndValues[i + 1]);
        }
        return new Refused(code, data, false);
    }

    /** A refusal decided before any route stands: it carries no attempted. */
    public static Refused beforeTheRoute(Code code, Object... namesAndValues) {
        Refused refused = of(code, namesAndValues);
        return new Refused(code, refused.data, true);
    }

    public Code code() {
        return code;
    }

    public Map<String, Object> data() {
        return data;
    }

    public boolean beforeTheRoute() {
        return beforeTheRoute;
    }
}
