/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes.isolation;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.probes.Answer;
import ai.kumbuka.guards.probes.Bindings;
import ai.kumbuka.guards.probes.Caller;
import ai.kumbuka.guards.probes.ProbeFixture.Role;
import ai.kumbuka.guards.probes.ServiceExtension;
import ai.kumbuka.guards.probes.ServiceUnderTest;
import ai.kumbuka.guards.statics.Findings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * {@code Kumbuka-Surface} decides nothing about entitlement: a caller with read
 * permissions only is refused the same with and without it (C14.4, ADR-0034;
 * C8.7).
 *
 * <p>The reader of the kit realm, whom the probe fixture grants reading the
 * visible scope and nothing else, creates in it, and changes the writer's
 * object there, on REST without the header and with
 * {@code Kumbuka-Surface: assistant}: each call is refused with one status and
 * one code, a permission refusal; {@code data.attempted} is the REST name
 * without the header and the tool name with it; the two bodies are otherwise
 * equal. Nothing is laid down or changed: the writer reads the object as it
 * was, and no listing of the scope holds the reader's title.
 *
 * <p>Admits no declared departure: C14.4 holds for every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class ReadOnlySurfaceHeaderProbe {

    private static final String HEADER = "Kumbuka-Surface";

    @Test
    void the_header_changes_the_names_of_a_refusal_for_a_reader_and_nothing_else(GuardProfile profile,
                                                                               ServiceUnderTest service) {
        Findings findings = Findings.of(profile, ReadOnlySurfaceHeaderProbe.class, "C14.4");
        Caller reader = service.reader();
        Caller writer = service.writer();
        Bindings visible = Bindings.in(service.fixture().scopes().visible());
        Map<String, Object> created = service.create(writer, visible);
        Bindings object = visible.at(String.valueOf(created.get("address")));

        Bindings create = visible.with(Bindings.fresh());
        same(findings, service, "create by the reader", Role.CREATE,
            service.rest(reader, Role.CREATE, create).send(),
            service.rest(reader, Role.CREATE, create).header(HEADER, "assistant").send());
        Bindings change = object.with(Bindings.fresh());
        String token = "\"" + created.get("conflict_token") + "\"";
        same(findings, service, "update of the writer's object by the reader", Role.UPDATE,
            service.rest(reader, Role.UPDATE, change).header("If-Match", token).send(),
            service.rest(reader, Role.UPDATE, change).header("If-Match", token).header(HEADER, "assistant").send());

        Answer read = service.rest(writer, Role.READ, object).send();
        if (!Objects.equals(read.at("conflict_token"), created.get("conflict_token"))) {
            findings.add("the writer's object after the reader's calls", "it changed: " + read);
        }
        Answer listed = service.rest(writer, Role.LIST, visible).query("page_size", 200).send();
        if (listed.body().contains(create.unique())) {
            findings.add("the scope after the reader's calls", "a listing holds the title the reader sent: the "
                + "reader's create was laid down");
        }
        findings.assertNoneAdmittingNoDeparture("a caller with read permissions only is refused the same with and "
                + "without Kumbuka-Surface, which changes the names alone",
            "Decide the permission in VerbSurface for both surfaces alike, and let the header choose the names of "
                + "the answer and nothing else (C14.4, C8.7).");
    }

    private static void same(Findings findings, ServiceUnderTest service, String what, Role role, Answer plain,
                             Answer assistant) {
        if (plain.status() != 403 || plain.reason() == null) {
            findings.add("REST " + what + " without the header", "answered " + plain + " where a permission refusal "
                + "403 is due");
        }
        if (assistant.status() != plain.status() || !Objects.equals(assistant.reason(), plain.reason())) {
            findings.add("REST " + what + " under the header", "answered " + assistant + " where the call without the "
                + "header answered " + plain.status() + " " + plain.reason() + "; the header decides nothing about "
                + "entitlement");
            return;
        }
        String restName = service.restName(role);
        String toolName = service.tool(role);
        if (!restName.equals(plain.at("data.attempted"))) {
            findings.add("REST " + what + " without the header", "data.attempted is " + plain.at("data.attempted")
                + " where the REST name " + restName + " is due");
        }
        if (!toolName.equals(assistant.at("data.attempted"))) {
            findings.add("REST " + what + " under the header", "data.attempted is " + assistant.at("data.attempted")
                + " where the tool name " + toolName + " is due");
        }
        if (!withoutAttempted(plain.map()).equals(withoutAttempted(assistant.map()))) {
            findings.add("REST " + what + " under the header", "the body " + assistant.body() + " differs from "
                + plain.body() + " beyond the name under data.attempted");
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> withoutAttempted(Map<String, Object> envelope) {
        Map<String, Object> copy = new LinkedHashMap<>(envelope);
        if (copy.get("data") instanceof Map<?, ?> data) {
            Map<String, Object> rest = new LinkedHashMap<>((Map<String, Object>) data);
            rest.remove("attempted");
            copy.put("data", rest);
        }
        return copy;
    }
}
