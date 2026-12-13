/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.skeletonproof;

import ai.kumbuka.guards.skeleton.SkeletonGenerator;
import org.testcontainers.DockerClientFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

/**
 * Writes the tree the invoked build builds: the service {@value #SERVICE} from
 * the skeleton, into {@code <root>/sample}, and the goals of its build in
 * {@code backend/invoker.properties} -- {@code verify}, and {@code -DskipITs}
 * where no Docker is reachable. The mode is written to
 * {@code <root>/mode.properties} for {@link GeneratedSkeletonTest}. A tree of an
 * earlier build is removed first, since the generator refuses a directory that
 * is not empty.
 */
public final class ProofSetup {

    /** The name of the service the proof writes. */
    public static final String SERVICE = "sample";

    /** Its base package. */
    public static final String BASE_PACKAGE = "ai.kumbuka.sample";

    private ProofSetup() {
    }

    public static void main(String[] args) throws IOException {
        Path root = Path.of(args[0]);
        remove(root);
        Path tree = root.resolve(SERVICE);
        SkeletonGenerator.generate(SkeletonGenerator.Request.of(SERVICE, BASE_PACKAGE, tree));
        boolean docker = DockerClientFactory.instance().isDockerAvailable();
        Files.writeString(tree.resolve("backend/invoker.properties"), "invoker.goals = verify"
            + (docker ? "" : " -DskipITs=true") + System.lineSeparator());
        Files.writeString(root.resolve("mode.properties"), "docker=" + docker + System.lineSeparator());
    }

    private static void remove(Path root) throws IOException {
        if (!Files.exists(root)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(root)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.delete(path);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });
        }
    }
}
