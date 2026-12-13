/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.core;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * The probes the kit builds, read from the source trees of the two artefacts
 * that carry them, as {@code ProbeNamesTest} reads them: every
 * {@code *Probe.java} under {@code static} and {@code probes}, written
 * {@code <package>.<Name>} relative to the package of its artefact. Read from
 * the sources and not from a list, so that a probe added to the kit is a
 * probe here without anyone writing it down.
 */
final class BuiltProbes {

    private static final Path STATIC = Path.of("../static/src/main/java/ai/kumbuka/guards/statics");
    private static final Path PROBES = Path.of("../probes/src/main/java/ai/kumbuka/guards/probes");

    private BuiltProbes() {
    }

    /** Every probe the kit builds, written {@code <package>.<Name>}. */
    static List<String> all() {
        List<String> built = new ArrayList<>();
        built.addAll(under(STATIC));
        built.addAll(under(PROBES));
        if (built.isEmpty()) {
            throw new IllegalStateException("no probe found under " + STATIC + " and " + PROBES
                + "; the test runs from the module directory of core");
        }
        return built;
    }

    /** The simple names of every probe the kit builds. */
    static List<String> simpleNames() {
        return all().stream().map(ProfileManifest::simpleName).toList();
    }

    private static List<String> under(Path root) {
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(f -> f.getFileName().toString().endsWith("Probe.java"))
                .map(f -> root.relativize(f).toString().replace('\\', '/'))
                .map(f -> f.substring(0, f.length() - ".java".length()).replace('/', '.'))
                .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
