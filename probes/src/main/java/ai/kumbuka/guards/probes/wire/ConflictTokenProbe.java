/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes.wire;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.probes.Answer;
import ai.kumbuka.guards.probes.Bindings;
import ai.kumbuka.guards.probes.Caller;
import ai.kumbuka.guards.probes.McpResult;
import ai.kumbuka.guards.probes.ProbeFixture.Role;
import ai.kumbuka.guards.probes.ServiceExtension;
import ai.kumbuka.guards.probes.ServiceUnderTest;
import ai.kumbuka.guards.probes.WireRules;
import ai.kumbuka.guards.statics.Findings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.Set;

/**
 * The conflict token, on the wire (C10.1, C10.3; DEC-0041).
 *
 * <p>REST carries it out as {@code ETag} and in as {@code If-Match}; MCP as the
 * top-level argument {@code conflict_token}, and both name one token. It is an
 * instant at microsecond precision in ISO-8601. Every effective write moves it
 * forward, so two writes one after the other give two rising tokens; a write
 * that changes nothing keeps it. A change without the token is
 * {@code CONFLICT_TOKEN_MISSING} 428; with a token that is no longer the
 * object's, {@code CONFLICT_TOKEN_STALE} 412 carrying the object's address,
 * current token, fields and service.
 *
 * <p>Two writes in one microsecond, and a clock set back, need the service's
 * clock and are not measured here. Admits no declared departure: C10.1 and
 * C10.3 hold for every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class ConflictTokenProbe {

    private static final Set<String> STALE_DATA = Set.of("address", "conflict_token", "fields", "service");

    @Test
    void the_token_travels_as_etag_and_if_match_and_moves_on_every_effective_write(GuardProfile profile,
                                                                                  ServiceUnderTest service) {
        Findings findings = Findings.of(profile, ConflictTokenProbe.class, "C10.1, C10.3");
        Caller writer = service.writer();
        Bindings bindings = Bindings.in(service.fixture().scopes().visible());
        Answer created = service.rest(writer, Role.CREATE, bindings).send();
        if (created.status() != 201 || created.text("address") == null) {
            throw new AssertionError("the create of the probe fixture failed over REST, so "
                + ConflictTokenProbe.class.getSimpleName() + " cannot judge: " + created);
        }
        Bindings object = bindings.at(created.text("address"));
        String token = created.text("conflict_token");
        etag(findings, "REST create", created, token);
        form(findings, "the token of a created object", token);
        Answer read = service.rest(writer, Role.READ, object).send();
        etag(findings, "REST read", read, token);
        if (!String.valueOf(token).equals(read.text("conflict_token"))) {
            findings.add("REST read", "carries the token " + read.text("conflict_token") + " where " + token
                + ", which nothing changed since, is due");
        }
        McpResult overMcp = writer.tool(service.tool(Role.READ), service.arguments(Role.READ, object));
        if (!String.valueOf(token).equals(overMcp.at("conflict_token"))) {
            findings.add("MCP read", "carries the token " + overMcp.at("conflict_token") + " where the REST token "
                + token + " is due: one token on both surfaces");
        }

        Answer missing = service.rest(writer, Role.UPDATE, object.with(Bindings.fresh())).send();
        String wrong = WireRules.refusal(missing, 428, "CONFLICT_TOKEN_MISSING");
        if (wrong != null) {
            findings.add("REST update without If-Match", wrong);
        }
        Bindings change = object.with(Bindings.fresh());
        Answer changed = service.rest(writer, Role.UPDATE, change).header("If-Match", "\"" + token + "\"").send();
        String next = changed.text("conflict_token");
        if (changed.status() != 200 || next == null) {
            findings.add("REST update under the current token", "answered " + changed + " where the change is due");
        } else {
            etag(findings, "REST update", changed, next);
            rising(findings, "REST update", token, next);
            Bindings secondChange = object.with(Bindings.fresh());
            Answer again = service.rest(writer, Role.UPDATE, secondChange)
                .header("If-Match", "\"" + next + "\"").send();
            String third = again.text("conflict_token");
            rising(findings, "a second REST update right after the first", next, third);
            Answer same = service.rest(writer, Role.UPDATE, secondChange)
                .header("If-Match", "\"" + third + "\"").send();
            if (third != null && !third.equals(same.text("conflict_token"))) {
                findings.add("REST update that changes nothing", "moved the token from " + third + " to "
                    + same.text("conflict_token") + " where a write that changes nothing keeps it (DEC-0041)");
            }
            Answer stale = service.rest(writer, Role.UPDATE, object.with(Bindings.fresh()))
                .header("If-Match", "\"" + token + "\"").send();
            staleRefusal(findings, "REST update under a token no longer the object's", stale.status() == 412,
                stale.map(), String.valueOf(same.text("conflict_token")), created.text("address"), stale.toString());
        }

        Map<String, Object> withoutToken = service.arguments(Role.UPDATE, object.with(Bindings.fresh()));
        wrong = WireRules.refusal(writer.tool(service.tool(Role.UPDATE), withoutToken), "CONFLICT_TOKEN_MISSING");
        if (wrong != null) {
            findings.add("MCP update without conflict_token", wrong);
        }
        Map<String, Object> staleOverMcp = service.arguments(Role.UPDATE, object.with(Bindings.fresh()));
        staleOverMcp.put("conflict_token", token);
        McpResult refused = writer.tool(service.tool(Role.UPDATE), staleOverMcp);
        String current = String.valueOf(writer.tool(service.tool(Role.READ), service.arguments(Role.READ, object))
            .at("conflict_token"));
        staleRefusal(findings, "MCP update under a token no longer the object's", refused.isError(),
            refused.structured(), current, created.text("address"), refused.toString());
        Map<String, Object> underCurrent = service.arguments(Role.UPDATE, object.with(Bindings.fresh()));
        underCurrent.put("conflict_token", current);
        McpResult accepted = writer.tool(service.tool(Role.UPDATE), underCurrent);
        if (accepted.isError()) {
            findings.add("MCP update under the current conflict_token", "answered " + accepted
                + " where the change is due");
        }

        findings.assertNoneAdmittingNoDeparture("the conflict token travels as ETag, If-Match and conflict_token, "
                + "moves forward on every effective write and is checked on every change",
            "Hand out updated_at at microsecond precision as the token, set it to max(now, previous + 1 microsecond) on an "
                + "effective write, and compare it with If-Match or conflict_token under the row lock (C10.1 to C10.3).");
    }

    private static void etag(Findings findings, String what, Answer answer, String token) {
        if (!("\"" + token + "\"").equals(answer.header("ETag"))) {
            findings.add(what, "carries the ETag " + answer.header("ETag") + " where the token in quotes, \"" + token
                + "\", is due (C10.3)");
        }
    }

    private static void form(Findings findings, String what, String token) {
        if (token == null || !WireRules.INSTANT.matcher(token).matches()) {
            findings.add(what, "is '" + token + "', which is no instant in ISO-8601 at microsecond precision (C10.1)");
        }
    }

    private static void rising(Findings findings, String what, String before, String after) {
        try {
            if (after == null || !Instant.parse(after).isAfter(Instant.parse(before))) {
                findings.add(what, "moved the token from " + before + " to " + after + " where a later one is due: "
                    + "the token never returns to an earlier value (C10.1)");
            }
        } catch (DateTimeParseException e) {
            findings.add(what, "handed out " + after + " after " + before + ", which is no instant (C10.1)");
        }
    }

    @SuppressWarnings("unchecked")
    private static void staleRefusal(Findings findings, String what, boolean refused, Map<String, Object> envelope,
                                     String current, String address, String shown) {
        if (!refused || !"CONFLICT_TOKEN_STALE".equals(envelope.get("reason"))) {
            findings.add(what, "answered " + shown + " where CONFLICT_TOKEN_STALE 412 is due");
            return;
        }
        Map<String, Object> data = envelope.get("data") instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
        if (!data.keySet().containsAll(STALE_DATA)) {
            findings.add(what, "carries data " + data.keySet() + " where address, conflict_token, fields and service "
                + "are due (DEC-0041)");
        }
        if (!current.equals(data.get("conflict_token")) || !address.equals(data.get("address"))) {
            findings.add(what, "carries the token " + data.get("conflict_token") + " at " + data.get("address")
                + " where the object's current token " + current + " at " + address + " is due");
        }
    }
}
