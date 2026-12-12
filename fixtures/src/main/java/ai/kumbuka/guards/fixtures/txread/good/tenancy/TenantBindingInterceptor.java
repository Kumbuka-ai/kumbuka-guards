/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.txread.good.tenancy;

/** The interceptor of the binding: bound, and holding no entity manager. */
@TenantBound
public class TenantBindingInterceptor {
    public Object around(Object call) {
        return call;
    }
}
