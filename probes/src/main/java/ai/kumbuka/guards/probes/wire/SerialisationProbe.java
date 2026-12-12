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
import ai.kumbuka.guards.probes.Json;
import ai.kumbuka.guards.probes.ProbeFixture.Role;
import ai.kumbuka.guards.probes.ServiceExtension;
import ai.kumbuka.guards.probes.ServiceUnderTest;
import ai.kumbuka.guards.probes.WireRules;
import ai.kumbuka.guards.statics.Findings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * How an answer is written (C7.2, C7.3): a member with no value is absent, and
 * an instant is ISO-8601 in UTC, to the microsecond at most.
 *
 * <p>Answers are collected over both surfaces -- an object created by the
 * fixture's create, read, listed, refused for a stale conflict token, removed
 * where the fixture removes, a not-found refusal, and the protocol's own
 * answers -- and every node of every answer is walked: no member is
 * {@code null}, and every text that reads as a date and a time has the one form.
 * The one member the protocol requires to stand as {@code null}, the
 * {@code id} of an answer to a request that could not be read, is held to that.
 *
 * <p>The service's mapper writing an instant finer than the microsecond can
 * only be asked in the process and is not measured here. Admits no declared
 * departure: C7.2 and C7.3 hold for every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class SerialisationProbe {

    private static final String STALE = "2000-01-01T00:00:00Z";

    @Test
    void no_member_is_null_and_every_instant_has_the_one_form(GuardProfile profile, ServiceUnderTest service) {
        Findings findings = Findings.of(profile, SerialisationProbe.class, "C7.2, C7.3");
        Caller writer = service.writer();
        Bindings bindings = Bindings.in(service.fixture().scopes().visible());
        Map<String, Object> created = service.create(writer, bindings);
        Bindings object = bindings.at(String.valueOf(created.get("address")));
        Bindings absent = bindings.at(service.fixture().addresses().absent());

        Map<String, Answer> answers = new LinkedHashMap<>();
        answers.put("MCP read", writer.tool(service.tool(Role.READ), service.arguments(Role.READ, object)).answer());
        answers.put("MCP list", writer.tool(service.tool(Role.LIST), service.arguments(Role.LIST, bindings)).answer());
        Map<String, Object> stale = service.arguments(Role.UPDATE, object);
        stale.put("conflict_token", STALE);
        answers.put("MCP update with a stale conflict token",
            writer.tool(service.tool(Role.UPDATE), stale).answer());
        answers.put("MCP read of an absent address",
            writer.tool(service.tool(Role.READ), service.arguments(Role.READ, absent)).answer());
        answers.put("MCP initialize", writer.rpc("initialize", Map.of()));
        answers.put("MCP tools/list", writer.rpc("tools/list", Map.of()));
        answers.put("MCP ping", writer.rpc("ping", Map.of()));
        answers.put("REST create", service.rest(writer, Role.CREATE, Bindings.in(bindings.scope())).send());
        answers.put("REST read", service.rest(writer, Role.READ, object).send());
        answers.put("REST list", service.rest(writer, Role.LIST, bindings).send());
        answers.put("REST update with a stale conflict token",
            service.rest(writer, Role.UPDATE, object).header("If-Match", "\"" + STALE + "\"").send());
        answers.put("REST read of an absent address", service.rest(writer, Role.READ, absent).send());
        if (service.fixture().call(Role.REMOVE).isPresent()) {
            String token = service.rest(writer, Role.READ, object).send().header("ETag");
            answers.put("REST remove", service.rest(writer, Role.REMOVE, object).header("If-Match", token).send());
        }
        answers.forEach((what, answer) -> walk(answer.json(), what + " $", findings));
        if (!answers.get("MCP update with a stale conflict token").body().contains("CONFLICT_TOKEN_STALE")) {
            findings.add("MCP update with a stale conflict token", "answered "
                + answers.get("MCP update with a stale conflict token") + " where CONFLICT_TOKEN_STALE with the "
                + "object's fields is due, so the refusal's members were not walked");
        }

        Answer unreadable = writer.request("POST", "/mcp").body("not json").send();
        Object envelope = unreadable.json();
        if (!(envelope instanceof Map<?, ?> map) || !map.containsKey("id") || map.get("id") != null) {
            findings.add("MCP answer to a request that is no JSON", "answered " + unreadable + " where the id member "
                + "stands as null, as JSON-RPC asks; the rule that a null member is absent does not take it away");
        }

        findings.assertNoneAdmittingNoDeparture("no member is null, and every instant is ISO-8601 in UTC to the "
                + "microsecond at most",
            "Set NON_NULL globally and write instants truncated to microseconds in UTC, in the one "
                + "ObjectMapperCustomizer of adapter.payload (C7.2, C7.3).");
    }

    private static void walk(Object node, String path, Findings findings) {
        if (node instanceof Map<?, ?> map) {
            map.forEach((name, member) -> {
                String at = path + "." + name;
                if (member == null) {
                    findings.add(at, "is null; a member without a value is absent (C7.2)");
                } else {
                    walk(member, at, findings);
                }
            });
        } else if (node instanceof List<?> list) {
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i) == null) {
                    findings.add(path + "[" + i + "]", "is null");
                } else {
                    walk(list.get(i), path + "[" + i + "]", findings);
                }
            }
        } else if (node instanceof String text && WireRules.LOOKS_LIKE_AN_INSTANT.matcher(text).matches()
                && !WireRules.INSTANT.matcher(text).matches()) {
            findings.add(path, "is the instant '" + text + "', which is not ISO-8601 in UTC to the microsecond (C7.3)");
        } else if (node instanceof String text && text.startsWith("{")) {
            Object nested = Json.read(text);
            if (nested instanceof Map<?, ?>) {
                walk(nested, path + "(text)", findings);
            }
        }
    }
}
