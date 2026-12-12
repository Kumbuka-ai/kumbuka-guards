/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.jboss.logging.Logger;
import org.jboss.logging.MDC;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * What both adapters share on the wire: the JSON writer, the refusal envelope
 * (C8.4), the request id (C14.2) and the answer to a failure nobody foresaw
 * (C8.3).
 */
final class Wire {

    static final String REQUEST_ID = "Kumbuka-Request-Id";
    static final ObjectMapper JSON = new ObjectMapper();

    private static final Logger LOG = Logger.getLogger(Wire.class);
    private static final Pattern UUID_FORM =
        Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    private Wire() {
    }

    /** The request id of the call: the one sent where it is a UUID, a fresh one otherwise; held in the MDC. */
    static String requestId(String sent, Defect defect) {
        String id = sent != null && (UUID_FORM.matcher(sent).matches()
            || (defect == Defect.REQUEST_ID && !sent.isBlank())) ? sent : UUID.randomUUID().toString();
        MDC.put("request_id", id);
        return id;
    }

    static void endOfCall() {
        MDC.remove("request_id");
    }

    static String write(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("an answer cannot be written", e);
        }
    }

    /** The envelope of a refusal; {@code attempted} names the call where the route stands. */
    static Map<String, Object> envelope(Refused refused, String attempted) {
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("reason", refused.code().name());
        envelope.put("message", refused.code().message());
        Map<String, Object> data = new LinkedHashMap<>();
        if (refused.code() != Code.NOT_FOUND && !refused.beforeTheRoute() && attempted != null) {
            data.put("attempted", attempted);
        }
        data.putAll(refused.data());
        if (!data.isEmpty()) {
            envelope.put("data", data);
        }
        return envelope;
    }

    /** The envelope of a failure nobody foresaw, logged once with its reference and the class names of its causes. */
    static Map<String, Object> unexpected(Throwable failure, String attempted, Defect defect) {
        String reference = UUID.randomUUID().toString();
        List<String> chain = new ArrayList<>();
        for (Throwable t = failure; t != null && chain.size() < 8; t = t.getCause()) {
            chain.add(t.getClass().getName());
        }
        Map<String, Object> data = new LinkedHashMap<>();
        if (attempted != null) {
            data.put("attempted", attempted);
        }
        if (defect == Defect.FAILURE_REFERENCE) {
            LOG.errorf("unexpected failure in %s: %s", attempted, String.join(" <- ", chain));
        } else {
            data.put("reference", reference);
            LOG.errorf("unexpected failure %s in %s: %s", reference, attempted, String.join(" <- ", chain));
        }
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("reason", Code.UNEXPECTED_FAILURE.name());
        envelope.put("message", Code.UNEXPECTED_FAILURE.message());
        envelope.put("data", data);
        return envelope;
    }
}
