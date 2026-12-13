/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.harness;

import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.core.GuardProfiles;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.launcher.LauncherDiscoveryRequest;
import org.junit.platform.launcher.TestExecutionListener;
import org.junit.platform.launcher.TestIdentifier;
import org.junit.platform.launcher.core.LauncherFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;
import static org.junit.platform.launcher.EngineFilter.includeEngines;
import static org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder.request;

/**
 * Runs one probe of the kit against one fixture profile, through the JUnit
 * Platform Launcher, and reports what it came to.
 *
 * <p>The probe receives the fixture profile from {@link GuardProfileExtension}:
 * the runner sets the configuration parameter
 * {@value GuardProfileExtension#PROFILE_RESOURCE} on its own launcher request, so
 * runs with different profiles are independent of each other, also in parallel.
 *
 * <p>A probe that passes only because nothing ran is no proof, so a run is
 * refused when the probe has no test, and counted as failed when one of its tests
 * is skipped or aborted, or when the probe is skipped as a whole: a probe the
 * profile does not bind (the manifests of the profiles) runs no test and is
 * reported as failed with the reason it was skipped.
 */
public final class ProbeRunner {

    private ProbeRunner() {
    }

    /** Runs {@code probe} against the profile in the class path resource {@code profileResource}. */
    public static ProbeOutcome run(Class<?> probe, String profileResource) {
        return run(probe, profileResource, Map.of());
    }

    /**
     * Runs {@code probe} against the profile in {@code profileResource}, with
     * further JUnit configuration parameters of this launcher request alone,
     * such as the probe fixture a black-box probe reads.
     */
    public static ProbeOutcome run(Class<?> probe, String profileResource, Map<String, String> configuration) {
        // A fixture profile the kit refuses is a defect of the test, not a red probe: it throws here.
        GuardProfiles.load(profileResource);
        LauncherDiscoveryRequest request = request()
            .selectors(selectClass(probe))
            .filters(includeEngines("junit-jupiter"))
            .configurationParameters(configuration)
            .configurationParameter(GuardProfileExtension.PROFILE_RESOURCE, profileResource)
            .build();
        Recorder recorder = new Recorder();
        LauncherFactory.create().execute(request, recorder);
        if (recorder.tests.get() == 0 && recorder.failures.isEmpty()) {
            throw new IllegalStateException("the probe " + probe.getName() + " ran no test against "
                + profileResource + "; a probe that runs nothing proves nothing");
        }
        ProbeOutcome.Verdict verdict = recorder.failures.isEmpty()
            ? ProbeOutcome.Verdict.PASSED : ProbeOutcome.Verdict.FAILED;
        return new ProbeOutcome(probe, profileResource, verdict, recorder.tests.get(), recorder.failures);
    }

    /** Collects the tests found and everything that did not succeed. */
    private static final class Recorder implements TestExecutionListener {

        private final AtomicLong tests = new AtomicLong();
        private final List<ProbeOutcome.Failure> failures = new ArrayList<>();

        @Override
        public void executionSkipped(TestIdentifier identifier, String reason) {
            if (identifier.isTest()) {
                tests.incrementAndGet();
            }
            add(identifier, "skipped: " + reason);
        }

        @Override
        public void executionFinished(TestIdentifier identifier, TestExecutionResult result) {
            if (identifier.isTest()) {
                tests.incrementAndGet();
            }
            if (result.getStatus() == TestExecutionResult.Status.SUCCESSFUL) {
                return;
            }
            String message = result.getThrowable()
                .map(t -> t.getMessage() == null ? t.getClass().getName() : t.getMessage())
                .orElse(result.getStatus().name());
            add(identifier, result.getStatus() == TestExecutionResult.Status.ABORTED ? "aborted: " + message : message);
        }

        private synchronized void add(TestIdentifier identifier, String message) {
            failures.add(new ProbeOutcome.Failure(identifier.getDisplayName(), message));
        }
    }
}
