/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.statics.ProbeSettings;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * What a black-box probe reads from the guard profile to start the service:
 * the image under test, the environment of the service, and the audience its
 * tokens must carry.
 *
 * <pre>
 * settings:
 *   Image:
 *     name: kumbuka-memory:probe              # required; never a fixed name in the probe
 *     dockerfile: src/main/docker/Dockerfile  # optional: the probe builds the image itself
 *     context: target/quarkus-app             # optional, with dockerfile; default its directory
 *   Environment:                              # the variables of the service, by its own names
 *     MEMORY_DB_JDBC_URL: "{database.jdbc-url}"
 *     MEMORY_OIDC_ISSUER: "{oidc.issuer}"
 *   Identity:
 *     audience: kumbuka-memory                # optional; default kumbuka-&lt;service&gt;
 *     writerRoles: owner                      # optional: realm roles the writers hold
 *     readerRoles: memory-reader              # optional: realm roles the reader holds
 * </pre>
 *
 * <p>The image comes from the profile and nowhere else; a profile without
 * {@code settings.Image.name} fails loud, naming the key. A name without a tag,
 * or with the tag {@code latest}, is refused: the probe measures one image.
 *
 * @param image       the image under test
 * @param dockerfile  the Dockerfile the probe builds the image from, where the build does not
 * @param context     the build context of {@code dockerfile}
 * @param environment the variables of the service, each value with its placeholders unresolved
 * @param audience    the audience the kit realm writes into every token
 * @param writerRoles the realm roles the writers of the kit realm hold, for a service that reads permissions from
 *                    the token's roles; empty by default
 * @param readerRoles the realm roles the reader of the kit realm holds, for the same kind of service; empty by
 *                    default
 */
public record ServiceSettings(String image, Optional<Path> dockerfile, Optional<Path> context,
                              Map<String, String> environment, String audience, List<String> writerRoles,
                              List<String> readerRoles) {

    private static final Pattern IMAGE = Pattern.compile(
        "[a-z0-9]+(?:[._-][a-z0-9]+)*(?::[0-9]+)?(?:/[a-z0-9]+(?:[._-][a-z0-9]+)*)*:[A-Za-z0-9_][A-Za-z0-9_.-]{0,127}");
    private static final Pattern VARIABLE = Pattern.compile("[A-Z][A-Z0-9_]*");
    private static final Pattern ROLE = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");

    public ServiceSettings {
        environment = Map.copyOf(environment);
        writerRoles = List.copyOf(writerRoles);
        readerRoles = List.copyOf(readerRoles);
    }

    /** The settings of {@code profile}, refused where a key is unknown, the image absent or a placeholder foreign. */
    public static ServiceSettings of(GuardProfile profile) {
        ProbeSettings image = ProbeSettings.of(profile, "Image", "name", "dockerfile", "context");
        String name = image.required("name", "a black-box probe starts the image the profile names and no other");
        if (!IMAGE.matcher(name).matches()) {
            throw new IllegalStateException("settings.Image.name is '" + name + "', which is no image name with a "
                + "tag; name the image under test with its tag, for example kumbuka-memory:probe");
        }
        if (name.endsWith(":latest")) {
            throw new IllegalStateException("settings.Image.name is '" + name + "'; the tag latest names no fixed "
                + "image, so name the tag the build gives the image under test");
        }
        Optional<Path> dockerfile = image.optional("dockerfile").map(Path::of);
        Optional<Path> context = image.optional("context").map(Path::of);
        if (context.isPresent() && dockerfile.isEmpty()) {
            throw new IllegalStateException("settings.Image.context is set without settings.Image.dockerfile; the "
                + "context is the one of the Dockerfile the probe builds");
        }
        if (dockerfile.isPresent() && context.isEmpty()) {
            context = Optional.of(dockerfile.get().toAbsolutePath().getParent());
        }
        Map<String, String> environment = new LinkedHashMap<>();
        profile.settingsFor("Environment").forEach((variable, value) -> {
            if (!VARIABLE.matcher(variable).matches()) {
                throw new IllegalStateException("settings.Environment." + variable + " is no environment variable; "
                    + "write it in upper case with digits and underscores");
            }
            Placeholders.check("settings.Environment." + variable, value, Placeholders.ENVIRONMENT);
            environment.put(variable, value);
        });
        ProbeSettings identity = ProbeSettings.of(profile, "Identity", "audience", "writerRoles", "readerRoles");
        String audience = identity.string("audience", "kumbuka-" + profile.service());
        List<String> writerRoles = roles(identity, "writerRoles");
        List<String> readerRoles = roles(identity, "readerRoles");
        return new ServiceSettings(name, dockerfile, context, environment, audience, writerRoles, readerRoles);
    }

    private static List<String> roles(ProbeSettings identity, String key) {
        List<String> roles = identity.list(key, List.of());
        for (String role : roles) {
            if (!ROLE.matcher(role).matches()) {
                throw new IllegalStateException("settings.Identity." + key + " names '" + role + "', which is no role "
                    + "name; write the realm roles separated by commas");
            }
        }
        return roles;
    }
}
