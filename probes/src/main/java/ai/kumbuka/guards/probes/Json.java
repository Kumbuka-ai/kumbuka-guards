/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import com.fasterxml.jackson.core.JsonProcessingException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reading and writing the JSON of the wire, without a model of any service. */
public final class Json {

    private Json() {
    }

    /** The member at the dotted {@code path} of {@code value}; a segment may be a list index. */
    public static Object at(Object value, String path) {
        Object current = value;
        for (String segment : path.split("\\.")) {
            if (current instanceof Map<?, ?> map) {
                current = map.get(segment);
            } else if (current instanceof List<?> list && segment.matches("[0-9]+")
                    && Integer.parseInt(segment) < list.size()) {
                current = list.get(Integer.parseInt(segment));
            } else {
                return null;
            }
        }
        return current;
    }

    /** The texts of the list at {@code path}, or null where there is no list. */
    public static List<String> texts(Object value, String path) {
        if (!(at(value, path) instanceof List<?> list)) {
            return null;
        }
        List<String> texts = new ArrayList<>();
        list.forEach(element -> texts.add(String.valueOf(element)));
        return texts;
    }

    /** {@code value} as JSON text. */
    public static String write(Object value) {
        try {
            return ProbeFixture.json().writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** {@code text} parsed, or null where it is no JSON. */
    public static Object read(String text) {
        try {
            return ProbeFixture.json().readValue(text, Object.class);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    /** A deep copy of a map of the wire, so that a probe may change it. */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> copy(Map<String, Object> map) {
        Object copied = read(write(map));
        return copied instanceof Map<?, ?> m ? (Map<String, Object>) m : new LinkedHashMap<>();
    }

    /** An ordered map of names and values: name, value, name, value. */
    public static Map<String, Object> object(Object... namesAndValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            map.put((String) namesAndValues[i], namesAndValues[i + 1]);
        }
        return map;
    }
}
