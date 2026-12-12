/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Forms the contract fixes for every service and that more than one probe
 * reads: the refusal envelope, a UUID, an instant. Written from the contract,
 * never from an answer.
 */
public final class WireRules {

    /** A name and a value no declaration holds; a refusal never repeats it. */
    public static final String MARK = "zzprobe7781";

    /** A UUID in its canonical lower-case form. */
    public static final Pattern UUID_FORM =
        Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    /** An instant as C7.3 writes it: ISO-8601 in UTC, to the microsecond at most. */
    public static final Pattern INSTANT = Pattern.compile("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d{1,6})?Z");

    /** Anything that reads as a date and a time, which then must have the one form. */
    public static final Pattern LOOKS_LIKE_AN_INSTANT = Pattern.compile("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}.*");

    private WireRules() {
    }

    /**
     * What is wrong with an envelope that should be {@code NOT_FOUND} (C8.4):
     * another reason, a {@code data} member of any content, or a member beside
     * {@code reason} and {@code message}.
     */
    public static List<String> notFoundOffences(Map<String, Object> envelope) {
        List<String> offences = new ArrayList<>();
        if (!"NOT_FOUND".equals(envelope.get("reason"))) {
            offences.add("the reason is " + envelope.get("reason"));
        }
        if (envelope.containsKey("data")) {
            offences.add("NOT_FOUND carries data");
        }
        envelope.keySet().stream()
            .filter(key -> !List.of("reason", "message", "data").contains(key))
            .forEach(key -> offences.add("NOT_FOUND carries " + key));
        return offences;
    }

    /** The REST answer {@code answer} is the refusal {@code code} with {@code status}; else what it is. */
    public static String refusal(Answer answer, int status, String code) {
        if (answer.status() == status && code.equals(answer.reason())) {
            return null;
        }
        return "answered " + answer + " where " + status + " " + code + " is due";
    }

    /** The tool result {@code result} is the refusal {@code code}; else what it is. */
    public static String refusal(McpResult result, String code) {
        if (result.isError() && code.equals(result.at("reason"))) {
            return null;
        }
        return "answered " + result + " where a tool error " + code + " is due";
    }
}
