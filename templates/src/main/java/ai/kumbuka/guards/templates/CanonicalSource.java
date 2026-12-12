/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.templates;

import java.util.regex.Pattern;

/**
 * One canonical source.
 *
 * @param path     the path below {@code canonical/}: {@code <family>/<package>/<Class>.java}
 * @param family   the family, the first segment of the path
 * @param copyPath where the copy stands below the directory of the service's
 *                 base package: the path without the family
 * @param text     the source, in UTF-8, as the kit carries it
 */
public record CanonicalSource(String path, String family, String copyPath, String text) {

    private static final Pattern PATH = Pattern.compile("[a-z]+/([a-z][a-z0-9_]*/)+[A-Z][A-Za-z0-9]*\\.java");

    /** The source at {@code path}, refusing a path that is not {@code <family>/<package>/<Class>.java}. */
    static CanonicalSource of(String path, String text) {
        if (!PATH.matcher(path).matches()) {
            throw new IllegalStateException("the canonical source " + path + " is not <family>/<package>/<Class>.java");
        }
        int slash = path.indexOf('/');
        return new CanonicalSource(path, path.substring(0, slash), path.substring(slash + 1), text);
    }

    /** The fully qualified name of the copy in the service {@code name} names. */
    public String copyClass(ServiceName name) {
        return name.basePackage() + "." + copyPath.substring(0, copyPath.length() - ".java".length()).replace('/', '.');
    }

    /** The package of the copy relative to the base package, such as {@code tenancy}. */
    public String layer() {
        return copyPath.substring(0, copyPath.lastIndexOf('/')).replace('/', '.');
    }
}
