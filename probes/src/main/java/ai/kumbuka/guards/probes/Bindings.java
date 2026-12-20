/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import com.fasterxml.jackson.databind.JsonNode;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;

/**
 * The values a call's template is rendered with: the scope, the address of
 * the object, and a value unique to the rendering, so that two creates never
 * meet at one address unless a probe wants them to.
 *
 * @param scope   {@code {scope}}
 * @param address {@code {address}}, and {@code {path}} derived from it; null where the call names no object
 * @param unique  {@code {unique}}: lower-case letters and digits
 */
public record Bindings(String scope, String address, String unique) {

    private static final SecureRandom RANDOM = new SecureRandom();

    /** Bindings for {@code scope} with a fresh unique value and no object. */
    public static Bindings in(String scope) {
        return new Bindings(scope, null, fresh());
    }

    /** A fresh unique value: {@code u} and twelve hex digits. */
    public static String fresh() {
        byte[] bytes = new byte[6];
        RANDOM.nextBytes(bytes);
        return "u" + HexFormat.of().formatHex(bytes);
    }

    public Bindings at(String objectAddress) {
        return new Bindings(scope, objectAddress, unique);
    }

    public Bindings with(String otherUnique) {
        return new Bindings(scope, address, otherUnique);
    }

    public Bindings inScope(String otherScope) {
        return new Bindings(otherScope, address, unique);
    }

    /** The REST path of {@code address}: {@code /api/} and the address without its scheme (C3.1, C6.4). */
    public String path() {
        return pathOf(address);
    }

    /** The REST path of a complete address. */
    public static String pathOf(String address) {
        if (address == null) {
            throw new IllegalStateException("the call names an object, and the probe gave it no address");
        }
        return "/api/" + address.substring(address.indexOf("://") + 3);
    }

    /**
     * A path {@code depth} segments below the REST path of {@code address}, each
     * segment the kit's marker {@link WireRules#MARK}: the path the probes ask
     * where they expect that no route carries it.
     */
    public static String below(String address, int depth) {
        if (depth < 1) {
            throw new IllegalArgumentException("a path below an object is at least one segment deep, not " + depth);
        }
        return pathOf(address) + ("/" + WireRules.MARK).repeat(depth);
    }

    /** The scope of a complete address: its first segment after the scheme. */
    public static String scopeOf(String address) {
        String rest = address.substring(address.indexOf("://") + 3);
        return rest.substring(0, rest.indexOf('/'));
    }

    /** {@code address} with its scope replaced by {@code scope}. */
    public static String withScope(String address, String scope) {
        String scheme = address.substring(0, address.indexOf("://") + 3);
        String rest = address.substring(scheme.length());
        return scheme + scope + rest.substring(rest.indexOf('/'));
    }

    /** {@code template} with every placeholder replaced. */
    public String render(String template) {
        Matcher m = Placeholders.PLACEHOLDER.matcher(template);
        StringBuilder rendered = new StringBuilder();
        while (m.find()) {
            String value = switch (m.group(1)) {
                case "scope" -> scope;
                case "address" -> address == null ? path() : address;
                case "path" -> path();
                case "unique" -> unique;
                default -> throw new IllegalStateException("no value for {" + m.group(1) + "}");
            };
            m.appendReplacement(rendered, Matcher.quoteReplacement(value));
        }
        m.appendTail(rendered);
        return rendered.toString();
    }

    /** The JSON template rendered into maps, lists and values. */
    public Object render(JsonNode template) {
        if (template.isTextual()) {
            return render(template.asText());
        }
        if (template.isObject()) {
            Map<String, Object> rendered = new LinkedHashMap<>();
            template.fields().forEachRemaining(member -> rendered.put(member.getKey(), render(member.getValue())));
            return rendered;
        }
        if (template.isArray()) {
            List<Object> rendered = new ArrayList<>();
            template.forEach(element -> rendered.add(render(element)));
            return rendered;
        }
        if (template.isNull()) {
            return null;
        }
        return ProbeFixture.json().convertValue(template, Object.class);
    }
}
