/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;

/**
 * Hands a black-box probe the running service as a test method parameter.
 *
 * <p>A probe declares {@code @ExtendWith({GuardProfileExtension.class,
 * ServiceExtension.class})} and takes a {@link ServiceUnderTest}; it never
 * starts a container itself. The service is started from the profile the
 * launcher request carries (see {@link GuardProfileExtension}) and the probe
 * fixture in the class path resource {@value ProbeFixtures#DEFAULT_RESOURCE},
 * or the one the JUnit configuration parameter {@value #FIXTURE_RESOURCE}
 * names. A parameter marked {@link Isolated} gets a service of its own.
 */
public final class ServiceExtension implements ParameterResolver {

    /** The JUnit configuration parameter naming the class path resource of the probe fixture. */
    public static final String FIXTURE_RESOURCE = "kumbuka.guards.probe-fixture";

    private static final ExtensionContext.Namespace NAMESPACE = ExtensionContext.Namespace.create(ServiceExtension.class);

    @Override
    public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
        return parameter.getParameter().getType() == ServiceUnderTest.class;
    }

    @Override
    public ServiceUnderTest resolveParameter(ParameterContext parameter, ExtensionContext context) {
        GuardProfile profile = GuardProfileExtension.profile(context);
        String resource = context.getConfigurationParameter(FIXTURE_RESOURCE).orElse(ProbeFixtures.DEFAULT_RESOURCE);
        ProbeFixture fixture = context.getRoot().getStore(NAMESPACE)
            .computeIfAbsent(resource, ProbeFixtures::load, ProbeFixture.class);
        if (parameter.isAnnotated(Isolated.class)) {
            Environments.OwnService isolated = Environments.isolated(profile, fixture);
            context.getStore(NAMESPACE).put(parameter.getIndex(), isolated);
            return isolated.service();
        }
        return Environments.shared(profile, fixture);
    }
}
