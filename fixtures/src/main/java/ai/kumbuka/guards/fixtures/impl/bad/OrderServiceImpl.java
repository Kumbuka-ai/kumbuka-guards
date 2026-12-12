/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.impl.bad;

/** THE PLANTED DEFECT: a class named after its interface plus "Impl". */
public class OrderServiceImpl implements OrderService {

    @Override
    public long place(String item) {
        return item.length();
    }
}
