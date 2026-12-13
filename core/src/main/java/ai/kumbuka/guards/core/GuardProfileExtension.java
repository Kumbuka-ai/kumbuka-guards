/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.core;

import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;

import java.util.Map;

/**
 * Hands a probe its {@link GuardProfile} as a test method parameter.
 *
 * <p>A probe declares {@code @ExtendWith(GuardProfileExtension.class)} and takes a
 * {@code GuardProfile} parameter; it never reads the profile itself. In a
 * service's build the profile is the class path resource
 * {@value GuardProfiles#DEFAULT_RESOURCE}. The kit's harness runs a probe with
 * the JUnit configuration parameter {@value #PROFILE_RESOURCE} set to a fixture
 * profile instead. Like every JUnit configuration parameter it can also be set
 * as a system property or in {@code junit-platform.properties}; a service has no
 * reason to, since its profile is the default resource.
 *
 * <p>The configuration parameter belongs to one launcher request, not to the JVM
 * or the thread, so two harness runs with different profiles do not see each
 * other's profile, also when Surefire or JUnit run them in parallel. The loaded
 * profile is kept in the root store of the request, once per resource.
 *
 * <p>It also holds the binding of the profiles: a probe of the kit that the
 * manifest of the profile's kind does not bind ({@link ProfileManifest}) is
 * skipped as a whole, with the reason, before any of its tests runs. Surefire
 * and Failsafe report it as skipped and the kit's harness as failed: a probe
 * the profile does not bind is never reported as passed. Classes outside the
 * packages of the kit's probes are not subject to the manifests.
 */
public final class GuardProfileExtension implements ParameterResolver, ExecutionCondition {

    /** The JUnit configuration parameter naming the class path resource of the profile. */
    public static final String PROFILE_RESOURCE = "kumbuka.guards.profile";

    private static final ExtensionContext.Namespace NAMESPACE =
        ExtensionContext.Namespace.create(GuardProfileExtension.class);

    private static final String MANIFESTS = "manifests";

    @Override
    public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
        return parameter.getParameter().getType() == GuardProfile.class;
    }

    @Override
    public GuardProfile resolveParameter(ParameterContext parameter, ExtensionContext context) {
        return profile(context);
    }

    @Override
    public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
        if (context.getTestMethod().isPresent() || context.getTestClass().isEmpty()) {
            return ConditionEvaluationResult.enabled("the binding is decided for the probe as a whole");
        }
        Class<?> probe = context.getTestClass().get();
        if (!isKitProbe(probe)) {
            return ConditionEvaluationResult.enabled(probe.getName() + " is no probe of the kit");
        }
        ProfileKind kind = profile(context).profile();
        @SuppressWarnings("unchecked")
        Map<ProfileKind, ProfileManifest> manifests = context.getRoot().getStore(NAMESPACE)
            .getOrComputeIfAbsent(MANIFESTS, key -> ProfileManifest.all(), Map.class);
        return manifests.get(kind).binds(probe.getSimpleName())
            ? ConditionEvaluationResult.enabled(probe.getSimpleName() + " is bound by the profile " + kind.yamlName())
            : ConditionEvaluationResult.disabled(probe.getSimpleName() + " is not bound by the profile "
                + kind.yamlName() + ": the manifest " + ProfileManifest.resource(kind) + " does not list it, so it "
                + "does not run against this repository");
    }

    /** Whether {@code type} is a probe of the kit: a class named {@code *Probe} in the packages of the probes. */
    static boolean isKitProbe(Class<?> type) {
        String name = type.getName();
        return type.getSimpleName().endsWith("Probe") && type.getEnclosingClass() == null
            && (name.startsWith("ai.kumbuka.guards.statics.") || name.startsWith("ai.kumbuka.guards.probes."));
    }

    /**
     * The profile of the launcher request {@code context} belongs to, loaded once
     * per resource; for an extension of the kit that needs the profile beside
     * the probe, such as the one that starts the service of a black-box probe.
     */
    public static GuardProfile profile(ExtensionContext context) {
        String resource = context.getConfigurationParameter(PROFILE_RESOURCE).orElse(GuardProfiles.DEFAULT_RESOURCE);
        return context.getRoot().getStore(NAMESPACE)
            .computeIfAbsent(resource, GuardProfiles::load, GuardProfile.class);
    }
}
