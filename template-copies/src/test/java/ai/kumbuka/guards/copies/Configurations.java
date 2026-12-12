/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.copies;

import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfigBuilder;
import org.eclipse.microprofile.config.Config;
import org.eclipse.microprofile.config.spi.ConfigProviderResolver;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Configurations a test assembles: exactly what it names, with nothing of the
 * machine behind it, and the shipped file of this module's test resources
 * under them where a case asks for it.
 */
public final class Configurations {

    /** A configuration as a service ships it: the tenant key read from its variable, with no default. */
    public static final Path SHIPPED = Path.of("src/test/resources/shipped/application.properties");

    private Configurations() {
    }

    /** A configuration with exactly the names and values given, in pairs. */
    public static Config of(String... namesAndValues) {
        return builder(namesAndValues).build();
    }

    /** The shipped file, with the names and values given in a source of higher ordinal on top. */
    public static Config shipped(String... namesAndValues) {
        try {
            return builder(namesAndValues)
                .withSources(new PropertiesConfigSource(SHIPPED.toUri().toURL(), 100))
                .build();
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + SHIPPED, e);
        }
    }

    /**
     * Runs {@code action} with {@code config} as the ambient configuration, the
     * one {@code ConfigProvider.getConfig()} answers: registered for a class
     * loader of its own, set as the thread's context class loader for the
     * action, so that no configuration registered before is touched.
     */
    public static void ambient(Config config, Runnable action) {
        ConfigProviderResolver resolver = ConfigProviderResolver.instance();
        Thread thread = Thread.currentThread();
        ClassLoader previous = thread.getContextClassLoader();
        ClassLoader own = new URLClassLoader(new URL[0], previous);
        resolver.registerConfig(config, own);
        thread.setContextClassLoader(own);
        try {
            action.run();
        } finally {
            thread.setContextClassLoader(previous);
            resolver.releaseConfig(config);
        }
    }

    private static SmallRyeConfigBuilder builder(String... namesAndValues) {
        Map<String, String> properties = new LinkedHashMap<>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            properties.put(namesAndValues[i], namesAndValues[i + 1]);
        }
        SmallRyeConfigBuilder builder = new SmallRyeConfigBuilder().addDefaultInterceptors();
        if (!properties.isEmpty()) {
            builder.withSources(new PropertiesConfigSource(properties, "the test's own", 500));
        }
        return builder;
    }
}
