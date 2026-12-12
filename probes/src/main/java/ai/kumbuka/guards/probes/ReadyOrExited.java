/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import org.testcontainers.containers.ContainerLaunchException;
import org.testcontainers.containers.wait.strategy.AbstractWaitStrategy;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;

/**
 * Waits until the service's readiness answers 200, and gives up at once where
 * its container has stopped: an image that refuses to start -- a migration that
 * refuses a role, a database it cannot migrate -- exits, and a probe that
 * expects that refusal should learn it in seconds, not after the timeout.
 */
final class ReadyOrExited extends AbstractWaitStrategy {

    private static final Duration POLL = Duration.ofMillis(500);

    ReadyOrExited(Duration timeout) {
        withStartupTimeout(timeout);
    }

    @Override
    protected void waitUntilReady() {
        Instant deadline = Instant.now().plus(startupTimeout);
        while (Instant.now().isBefore(deadline)) {
            if (!waitStrategyTarget.isRunning()) {
                throw new ContainerLaunchException("the container of the service stopped before it became ready");
            }
            if (ready()) {
                return;
            }
            try {
                Thread.sleep(POLL.toMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ContainerLaunchException("interrupted while waiting for the service", e);
            }
        }
        throw new ContainerLaunchException("the service did not become ready within " + startupTimeout);
    }

    private boolean ready() {
        try {
            URI uri = URI.create("http://" + waitStrategyTarget.getHost() + ":"
                + waitStrategyTarget.getMappedPort(KitContainers.SERVICE_PORT) + "/q/health/ready");
            HttpResponse<Void> response = Caller.HTTP.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5))
                .GET().build(), HttpResponse.BodyHandlers.discarding());
            return response.statusCode() == 200;
        } catch (IOException | RuntimeException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
