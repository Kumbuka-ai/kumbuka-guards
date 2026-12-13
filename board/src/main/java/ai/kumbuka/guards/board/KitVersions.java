/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.board;

import java.util.Comparator;

/**
 * The order of kit versions as the release workflow writes them, {@code X.Y.Z}
 * from the tag: the numbers compared one by one as numbers, a missing number
 * as 0; a version with a qualifier ({@code 0.1.0-SNAPSHOT}) comes before the
 * same version without, and two qualifiers are compared as text.
 */
final class KitVersions {

    /** The order, oldest first. */
    static final Comparator<String> ORDER = KitVersions::compare;

    private KitVersions() {
    }

    static int compare(String left, String right) {
        String[] l = split(left);
        String[] r = split(right);
        String[] ln = l[0].split("\\.");
        String[] rn = r[0].split("\\.");
        for (int i = 0; i < Math.max(ln.length, rn.length); i++) {
            int order = Long.compare(number(ln, i, left), number(rn, i, right));
            if (order != 0) {
                return order;
            }
        }
        if (l[1].isEmpty() || r[1].isEmpty()) {
            return Boolean.compare(l[1].isEmpty(), r[1].isEmpty());
        }
        return l[1].compareTo(r[1]);
    }

    private static String[] split(String version) {
        int dash = version.indexOf('-');
        return dash < 0 ? new String[] {version, ""} : new String[] {version.substring(0, dash), version.substring(dash + 1)};
    }

    private static long number(String[] numbers, int i, String version) {
        if (i >= numbers.length) {
            return 0;
        }
        try {
            return Long.parseLong(numbers[i]);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + version + "' is no kit version; the kit is versioned X.Y.Z", e);
        }
    }
}
