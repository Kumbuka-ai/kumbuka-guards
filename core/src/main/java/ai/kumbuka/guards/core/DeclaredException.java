/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.core;

import java.util.Objects;

/**
 * A departure from one guard that a service declares in its profile.
 *
 * <p>A service never changes a guard to fit itself; where it departs, it says so
 * here, with the written reason a review reads. {@link GuardProfiles} refuses an
 * entry whose reason is empty.
 *
 * @param guard  the simple class name of the probe the departure is from
 * @param target the class, package, file or route that departs
 * @param reason why it departs
 */
public record DeclaredException(String guard, String target, String reason) {

    public DeclaredException {
        Objects.requireNonNull(guard, "guard");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(reason, "reason");
    }
}
