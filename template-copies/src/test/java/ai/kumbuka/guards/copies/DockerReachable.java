/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.copies;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Whether a Docker daemon is configured for this build: a {@code DOCKER_HOST}
 * or the daemon's socket. The condition of the runtime tests, in place of the
 * one of Testcontainers, which answers "no Docker" for a {@code @QuarkusTest}
 * class whose condition is evaluated in Quarkus' class loader. Where Docker is
 * configured and does not answer, the test fails rather than stands down.
 */
public final class DockerReachable {

    private DockerReachable() {
    }

    /** True where a daemon is configured; the runtime tests are skipped, never passed, where none is. */
    public static boolean configured() {
        String host = System.getenv("DOCKER_HOST");
        return (host != null && !host.isBlank()) || Files.exists(Path.of("/var/run/docker.sock"));
    }
}
