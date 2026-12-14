/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The placeholders a profile's environment and a probe fixture's SQL files
 * are written with, {@code {name}}, and their values once the containers run.
 *
 * <p>Every service names its variables its own way ({@code MEMORY_OIDC_ISSUER},
 * {@code WORKLIST_TENANT_ID}), so the probe does not set them; the profile
 * does, under {@code settings.Environment}, with these placeholders for what
 * only the probe knows: where the database and the identity provider are, and
 * which tenants, tenant aliases and subjects the kit realm holds. A placeholder the kit does not
 * know is refused, naming the place it stands in.
 */
public final class Placeholders {

    /** A placeholder: lower-case words joined by dots and hyphens, in braces. */
    static final Pattern PLACEHOLDER = Pattern.compile("\\{([a-z][a-z0-9-]*(?:\\.[a-z][a-z0-9-]*)*)}");

    /** The placeholders of an environment value and of a fixture's SQL file. */
    public static final List<String> ENVIRONMENT = List.of(
        "database.jdbc-url", "database.host", "database.port", "database.name", "database.username",
        "database.password", "oidc.issuer", "oidc.audience", "tenant.a", "tenant.b",
        "organization.a", "organization.b",
        "subject.writer", "subject.second", "subject.reader", "subject.roleless", "subject.other");

    private final Map<String, String> values;

    private Placeholders(Map<String, String> values) {
        this.values = Map.copyOf(values);
    }

    /** The placeholders of the kit realm, which hold before any container runs. */
    public static Map<String, String> realm() {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("tenant.a", KitRealm.TENANT_A);
        values.put("tenant.b", KitRealm.TENANT_B);
        values.put("organization.a", KitRealm.ORGANIZATION_A);
        values.put("organization.b", KitRealm.ORGANIZATION_B);
        values.put("subject.writer", KitRealm.Identity.WRITER.subject());
        values.put("subject.second", KitRealm.Identity.SECOND.subject());
        values.put("subject.reader", KitRealm.Identity.READER.subject());
        values.put("subject.roleless", KitRealm.Identity.ROLELESS.subject());
        values.put("subject.other", KitRealm.Identity.OTHER.subject());
        return values;
    }

    /** The placeholders with the values given, which must name every one of {@link #ENVIRONMENT}. */
    public static Placeholders of(Map<String, String> values) {
        Set<String> missing = new TreeSet<>(ENVIRONMENT);
        missing.removeAll(values.keySet());
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("no value for the placeholders " + missing);
        }
        return new Placeholders(values);
    }

    /** The names of the placeholders {@code text} uses, in their order. */
    public static Set<String> names(String text) {
        Set<String> names = new LinkedHashSet<>();
        Matcher m = PLACEHOLDER.matcher(text);
        while (m.find()) {
            names.add(m.group(1));
        }
        return names;
    }

    /**
     * Refuses a placeholder in {@code text} that is not among {@code known},
     * naming {@code where} it stands.
     */
    public static void check(String where, String text, List<String> known) {
        for (String name : names(text)) {
            if (!known.contains(name)) {
                throw new IllegalStateException(where + " uses the placeholder {" + name + "}, which the kit does "
                    + "not know; it knows " + known.stream().map(k -> "{" + k + "}").toList());
            }
        }
    }

    /** {@code text} with every placeholder replaced by its value; {@code where} names it in a refusal. */
    public String resolve(String where, String text) {
        check(where, text, ENVIRONMENT);
        Matcher m = PLACEHOLDER.matcher(text);
        StringBuilder resolved = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(resolved, Matcher.quoteReplacement(values.get(m.group(1))));
        }
        m.appendTail(resolved);
        return resolved.toString();
    }
}
