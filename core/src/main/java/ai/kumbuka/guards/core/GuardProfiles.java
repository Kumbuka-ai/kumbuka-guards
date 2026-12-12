/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.core;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Reads a guard profile from the class path, or from a file, and refuses one the kit cannot trust.
 *
 * <p>Every refusal is a {@link GuardProfileException} naming the resource and
 * the field: a missing resource, a key the profile format does not know, an empty
 * required field, an unknown profile kind, a declared exception without its
 * reason, and two exceptions for the same guard and target.
 */
public final class GuardProfiles {

    /** The class path resource a service carries its profile in. */
    public static final String DEFAULT_RESOURCE = "kumbuka-guards.yaml";

    private static final Set<String> TOP_KEYS = Set.of("profile", "service", "basePackage", "exceptions", "settings");
    private static final Set<String> EXCEPTION_KEYS = Set.of("guard", "target", "reason");
    private static final Pattern SERVICE = Pattern.compile("[a-z][a-z0-9-]*");
    private static final Pattern PACKAGE = Pattern.compile("[a-z_][a-z0-9_]*(\\.[a-z_][a-z0-9_]*)*");

    private GuardProfiles() {
    }

    /** The profile of the repository under test, from {@value #DEFAULT_RESOURCE}. */
    public static GuardProfile load() {
        return load(DEFAULT_RESOURCE);
    }

    /** The profile in the class path resource {@code resource}. */
    public static GuardProfile load(String resource) {
        return parse(resource, read(resource));
    }

    /**
     * The profile in the file {@code file}, refused as a class path resource is:
     * for a tool that runs in a service's module directory rather than on its
     * test class path, such as the sync tool of the canonical sources.
     */
    public static GuardProfile load(Path file) {
        String resource = file.toString();
        if (!Files.isRegularFile(file)) {
            throw new GuardProfileException(resource, "no such file");
        }
        try (InputStream in = Files.newInputStream(file)) {
            return parse(resource, tree(resource, in));
        } catch (IOException e) {
            throw new GuardProfileException(resource, "not readable: " + e.getMessage(), e);
        }
    }

    private static GuardProfile parse(String resource, JsonNode root) {
        if (!root.isObject()) {
            throw new GuardProfileException(resource, "the profile must be a mapping of keys");
        }
        unknownKeys(resource, "", root, TOP_KEYS);
        String kindName = required(resource, "profile", root.get("profile"));
        ProfileKind kind = ProfileKind.fromYamlName(kindName).orElseThrow(() -> new GuardProfileException(
            resource, "profile: unknown profile '" + kindName + "', expected one of " + kindNames()));
        String service = required(resource, "service", root.get("service"));
        if (!SERVICE.matcher(service).matches()) {
            throw new GuardProfileException(resource, "service: '" + service
                + "' is not a service name (lower-case letters, digits and hyphens)");
        }
        String basePackage = required(resource, "basePackage", root.get("basePackage"));
        if (!PACKAGE.matcher(basePackage).matches()) {
            throw new GuardProfileException(resource, "basePackage: '" + basePackage + "' is not a Java package");
        }
        return new GuardProfile(kind, service, basePackage,
            exceptions(resource, root.get("exceptions")), settings(resource, root.get("settings")));
    }

    private static JsonNode read(String resource) {
        URL url = locate(resource);
        if (url == null) {
            throw new GuardProfileException(resource, "not found on the class path");
        }
        try (InputStream in = url.openStream()) {
            return tree(resource, in);
        } catch (IOException e) {
            throw new GuardProfileException(resource, "not readable as YAML: " + e.getMessage(), e);
        }
    }

    private static JsonNode tree(String resource, InputStream in) throws IOException {
        JsonNode root;
        try {
            root = new YAMLMapper().readTree(in);
        } catch (IOException e) {
            throw new GuardProfileException(resource, "not readable as YAML: " + e.getMessage(), e);
        }
        if (root == null || root.isMissingNode()) {
            throw new GuardProfileException(resource, "the profile is empty");
        }
        return root;
    }

    private static URL locate(String resource) {
        ClassLoader context = Thread.currentThread().getContextClassLoader();
        URL url = context == null ? null : context.getResource(resource);
        return url != null ? url : GuardProfiles.class.getClassLoader().getResource(resource);
    }

    private static List<DeclaredException> exceptions(String resource, JsonNode node) {
        List<DeclaredException> exceptions = new ArrayList<>();
        if (node == null || node.isNull()) {
            return exceptions;
        }
        if (!node.isArray()) {
            throw new GuardProfileException(resource, "exceptions: must be a list");
        }
        for (int i = 0; i < node.size(); i++) {
            String field = "exceptions[" + i + "]";
            JsonNode entry = node.get(i);
            if (!entry.isObject()) {
                throw new GuardProfileException(resource, field + ": must be a mapping of guard, target and reason");
            }
            unknownKeys(resource, field + ".", entry, EXCEPTION_KEYS);
            String guard = required(resource, field + ".guard", entry.get("guard"));
            String target = required(resource, field + ".target", entry.get("target"));
            if (blank(entry.get("reason"))) {
                throw new GuardProfileException(resource, field + ".reason: the exception from " + guard
                    + " for " + target + " has no reason; a departure is declared with its written reason");
            }
            String reason = required(resource, field + ".reason", entry.get("reason"));
            for (int j = 0; j < exceptions.size(); j++) {
                DeclaredException earlier = exceptions.get(j);
                if (earlier.guard().equals(guard) && earlier.target().equals(target)) {
                    throw new GuardProfileException(resource, field + ": duplicate of exceptions[" + j
                        + "] (guard " + guard + ", target " + target + ")");
                }
            }
            exceptions.add(new DeclaredException(guard, target, reason));
        }
        return exceptions;
    }

    private static Map<String, Map<String, String>> settings(String resource, JsonNode node) {
        Map<String, Map<String, String>> settings = new LinkedHashMap<>();
        if (node == null || node.isNull()) {
            return settings;
        }
        if (!node.isObject()) {
            throw new GuardProfileException(resource, "settings: must be a mapping of guard names");
        }
        node.fields().forEachRemaining(guard -> {
            String field = "settings." + guard.getKey();
            if (!guard.getValue().isObject()) {
                throw new GuardProfileException(resource, field + ": must be a mapping of keys to values");
            }
            Map<String, String> values = new LinkedHashMap<>();
            guard.getValue().fields().forEachRemaining(value -> {
                if (!value.getValue().isValueNode() || value.getValue().isNull()) {
                    throw new GuardProfileException(resource, field + "." + value.getKey() + ": must be a value");
                }
                values.put(value.getKey(), value.getValue().asText());
            });
            settings.put(guard.getKey(), values);
        });
        return settings;
    }

    private static void unknownKeys(String resource, String prefix, JsonNode node, Set<String> known) {
        for (Iterator<String> names = node.fieldNames(); names.hasNext(); ) {
            String name = names.next();
            if (!known.contains(name)) {
                throw new GuardProfileException(resource, prefix + name + ": unknown key, expected one of "
                    + known.stream().sorted().collect(Collectors.joining(", ")));
            }
        }
    }

    private static String required(String resource, String field, JsonNode node) {
        if (blank(node)) {
            throw new GuardProfileException(resource, field + ": required and must not be empty");
        }
        if (!node.isValueNode()) {
            throw new GuardProfileException(resource, field + ": must be a value");
        }
        return node.asText().strip();
    }

    private static boolean blank(JsonNode node) {
        return node == null || node.isNull() || (node.isTextual() && node.asText().isBlank());
    }

    private static String kindNames() {
        return Arrays.stream(ProfileKind.values()).map(ProfileKind::yamlName).collect(Collectors.joining(", "));
    }
}
