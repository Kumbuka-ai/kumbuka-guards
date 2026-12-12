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

import java.util.List;
import java.util.UUID;

/**
 * Every call carries a request id (C14.2): the service takes
 * {@code Kumbuka-Request-Id} where it is a UUID, mints one otherwise, holds it
 * as {@code request_id} for the duration of the call, and returns it in the
 * response header, on an answer and on a refusal, on both surfaces.
 *
 * <p>A value that is no UUID is neither adopted nor echoed: the answer carries
 * a fresh one, and each call its own. That the call held the id is read from
 * the service's own output: the line its write logs (C13.3) carries the id,
 * through the log format of C13.1.
 *
 * <p>Admits no declared departure: C14.2 holds for every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class RequestIdProbe {

    private static final String HEADER = "Kumbuka-Request-Id";

    @Test
    void a_uuid_is_taken_and_returned_and_anything_else_is_replaced(GuardProfile profile, ServiceUnderTest service)
            throws InterruptedException {
        Findings findings = Findings.of(profile, RequestIdProbe.class, "C14.2");
        Caller writer = service.writer();
        Bindings visible = Bindings.in(service.fixture().scopes().visible());

        String sent = UUID.randomUUID().toString();
        returned(findings, "REST list", service.rest(writer, Role.LIST, visible).header(HEADER, sent).send(), sent);
        Bindings absent = visible.at(service.fixture().addresses().absent());
        returned(findings, "REST read of an absent address, a refusal",
            service.rest(writer, Role.READ, absent).header(HEADER, sent).send(), sent);
        Answer overMcp = writer.request("POST", "/mcp").header(HEADER, sent)
            .json(Json.object("jsonrpc", "2.0", "id", 1, "method", "tools/call", "params",
                Json.object("name", service.tool(Role.LIST), "arguments", service.arguments(Role.LIST, visible))))
            .send();
        returned(findings, "MCP tools/call", overMcp, sent);

        for (String foreign : List.of(WireRules.MARK, "1-1-1-1-1", "")) {
            Answer answer = service.rest(writer, Role.LIST, visible).header(HEADER, foreign).send();
            String id = answer.header(HEADER);
            if (id == null || !WireRules.UUID_FORM.matcher(id).matches() || id.equals(foreign)) {
                findings.add("REST list with the request id '" + foreign + "'", "returned " + id + " where a fresh "
                    + "UUID is due: a value that is no UUID is neither adopted nor echoed");
            }
        }
        String first = service.rest(writer, Role.LIST, visible).send().header(HEADER);
        String second = service.rest(writer, Role.LIST, visible).send().header(HEADER);
        if (first == null || !WireRules.UUID_FORM.matcher(first).matches() || first.equals(second)) {
            findings.add("REST list without a request id", "returned " + first + " and then " + second + " where "
                + "each call mints a UUID of its own");
        }

        String logged = UUID.randomUUID().toString();
        Answer created = service.rest(writer, Role.CREATE, Bindings.in(service.fixture().scopes().visible()))
            .header(HEADER, logged).send();
        if (created.status() / 100 != 2) {
            throw new AssertionError("the create of the probe fixture failed, so " + RequestIdProbe.class
                .getSimpleName() + " cannot read the line it logs: " + created);
        }
        boolean found = false;
        for (int attempt = 0; attempt < 20 && !found; attempt++) {
            found = service.logs().contains("[" + logged + "]");
            if (!found) {
                Thread.sleep(250);
            }
        }
        if (!found) {
            findings.add("the log of a REST create", "carries no line with [" + logged + "]: the write logs its "
                + "line (C13.3) with the request id held in the MDC as request_id (C13.1, C14.2)");
        }

        findings.assertNoneAdmittingNoDeparture("a request id that is a UUID is taken, held and returned, and any "
                + "other is replaced by a fresh one",
            "Take Kumbuka-Request-Id where it is a UUID, mint one otherwise, put it in the MDC as request_id for "
                + "the call and return it in the response header (C14.2).");
    }

    private static void returned(Findings findings, String what, Answer answer, String sent) {
        if (!sent.equals(answer.header(HEADER))) {
            findings.add(what, "returned the request id " + answer.header(HEADER) + " where " + sent
                + ", which the caller sent, is due");
        }
    }
}
