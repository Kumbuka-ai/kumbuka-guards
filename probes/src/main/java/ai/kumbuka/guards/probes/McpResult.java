/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import java.util.Map;

/**
 * The answer to one {@code tools/call}: the HTTP answer that carried it and
 * the tool result under {@code result}.
 *
 * @param answer the HTTP answer of the JSON-RPC request
 */
public record McpResult(Answer answer) {

    /** Whether the tool result is marked as an error (C4.4). */
    public boolean isError() {
        return Boolean.TRUE.equals(answer.at("result.isError"));
    }

    /** The structured content of the tool result; empty where there is none. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> structured() {
        return answer.at("result.structuredContent") instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }

    /** The text of the first content block, which carries the structured content as JSON. */
    public String text() {
        Object text = answer.at("result.content.0.text");
        return text instanceof String t ? t : "";
    }

    /** The member at {@code path} of the structured content. */
    public Object at(String path) {
        return Json.at(structured(), path);
    }

    /** The refusal code, or null where the call was answered. */
    public String reason() {
        return isError() && at("reason") instanceof String reason ? reason : null;
    }

    @Override
    public String toString() {
        return answer.toString();
    }
}
