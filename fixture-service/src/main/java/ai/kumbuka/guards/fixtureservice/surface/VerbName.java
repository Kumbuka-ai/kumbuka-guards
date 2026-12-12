/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice.surface;

/**
 * The name of a call of this service, as a text addressed to a caller or a log
 * line may name it (C12.3, C13.2).
 *
 * <p>One of the types a placeholder of a message bundle and a parameter of a
 * log facade may take. It is built only from the declaration, never from a
 * request: the constructor is private, and the one factory is reachable from
 * the package {@code surface} alone, where the declaration of the verbs lives.
 * Which of the service's own types a declared verb comes from, and how it is
 * spelled on each surface, is the service's; that the name of a call a request
 * carried has no way into a message is the rule held here.
 */
public final class VerbName {

    private final String name;

    private VerbName(String name) {
        this.name = name;
    }

    /** A declared verb's name, as one surface names it; called by the declaration alone. */
    static VerbName of(String declared) {
        return new VerbName(declared);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof VerbName that && name.equals(that.name);
    }

    @Override
    public int hashCode() {
        return name.hashCode();
    }

    @Override
    public String toString() {
        return name;
    }
}
