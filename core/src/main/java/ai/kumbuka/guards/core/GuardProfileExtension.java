/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.core;

import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;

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
 */
public final class GuardProfileExtension implements ParameterResolver {

    /** The JUnit configuration parameter naming the class path resource of the profile. */
    public static final String PROFILE_RESOURCE = "kumbuka.guards.profile";

    private static final ExtensionContext.Namespace NAMESPACE =
        ExtensionContext.Namespace.create(GuardProfileExtension.class);

    @Override
    public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
        return parameter.getParameter().getType() == GuardProfile.class;
    }

    @Override
    public GuardProfile resolveParameter(ParameterContext parameter, ExtensionContext context) {
        return profile(context);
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
