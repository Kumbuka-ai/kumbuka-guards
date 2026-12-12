/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import com.fasterxml.jackson.core.JsonProcessingException;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * One HTTP answer of the service under test, as it came over the wire: the
 * status, the headers and the body text, which the probes compare byte for
 * byte where the contract asks for one answer.
 *
 * @param status  the HTTP status
 * @param headers the headers, by name in lower case
 * @param body    the body as text, empty where there is none
 */
public record Answer(int status, Map<String, List<String>> headers, String body) {

    public Answer {
        Map<String, List<String>> lower = new TreeMap<>();
        headers.forEach((name, values) -> lower.put(name.toLowerCase(Locale.ROOT), List.copyOf(values)));
        headers = Map.copyOf(lower);
    }

    /** The first value of the header {@code name}, or null where it is absent. */
    public String header(String name) {
        List<String> values = headers.get(name.toLowerCase(Locale.ROOT));
        return values == null || values.isEmpty() ? null : values.get(0);
    }

    /** The body as JSON: a map, a list or a value; null where the body is empty or no JSON. */
    public Object json() {
        if (body.isBlank()) {
            return null;
        }
        try {
            return ProbeFixture.json().readValue(body, Object.class);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    /** The body as a JSON object; empty where it is none. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> map() {
        return json() instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }

    /** The member at the dotted {@code path} of the body, or null. */
    public Object at(String path) {
        return Json.at(json(), path);
    }

    /** The text at {@code path}, or null where there is none or it is no text. */
    public String text(String path) {
        return at(path) instanceof String text ? text : null;
    }

    /** The refusal code of the body, {@code reason}, or null. */
    public String reason() {
        return text("reason");
    }

    @Override
    public String toString() {
        return status + " " + (body.length() > 600 ? body.substring(0, 600) + "..." : body);
    }
}
