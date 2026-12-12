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
import ai.kumbuka.guards.probes.KitRealm;
import ai.kumbuka.guards.probes.ServiceExtension;
import ai.kumbuka.guards.probes.ServiceUnderTest;
import ai.kumbuka.guards.statics.Findings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * The health endpoints and {@code whoami}, and the difference between them
 * (C15.1, C16.1, C16.2).
 *
 * <p>{@code /q/health/live} and {@code /q/health/ready} answer UP without a
 * token, and readiness names the datasource check, so that ready means the
 * service reached its database. {@code GET /api/whoami} is the opposite: no
 * token is challenged, and a real token of the kit realm reads the subject of
 * the token, its {@code sub} and never the user name, and the tenant.
 *
 * <p>Admits no declared departure: C15.1 and C16 hold for every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class HealthAndWhoamiProbe {

    /** The name smallrye-health gives the check the datasource extension contributes to readiness. */
    static final String DATASOURCE_CHECK = "Database connections health check";

    @Test
    void health_answers_without_a_token_and_whoami_only_with_one(GuardProfile profile, ServiceUnderTest service) {
        Findings findings = Findings.of(profile, HealthAndWhoamiProbe.class, "C16.1, C16.2");

        Answer live = service.anonymous().get("/q/health/live");
        if (live.status() != 200 || !"UP".equals(live.at("status"))) {
            findings.add("GET /q/health/live without a token", "answered " + live + " where 200 UP is due (C16.1)");
        }
        Answer ready = service.anonymous().get("/q/health/ready");
        if (ready.status() != 200 || !"UP".equals(ready.at("status"))) {
            findings.add("GET /q/health/ready without a token", "answered " + ready + " where 200 UP is due (C16.1)");
        } else if (!ready.body().contains(DATASOURCE_CHECK)) {
            findings.add("GET /q/health/ready", "names no '" + DATASOURCE_CHECK + "' in " + ready + "; readiness "
                + "that does not ask the database answers UP for a service that never reached it");
        }

        Answer anonymous = service.anonymous().get("/api/whoami");
        if (anonymous.status() != 401) {
            findings.add("GET /api/whoami without a token", "answered " + anonymous + " where the protocol's "
                + "challenge, 401, is due (C15.1)");
        }
        Answer whoami = service.writer().get("/api/whoami");
        Object subject = service.claim(KitRealm.Identity.WRITER, "sub");
        if (whoami.status() != 200 || !String.valueOf(subject).equals(whoami.at("subject"))) {
            findings.add("GET /api/whoami with a token", "answered " + whoami + " where the subject of the token, "
                + subject + ", is due under subject (C16.2)");
        }
        if (KitRealm.Identity.WRITER.username().equals(whoami.at("subject"))) {
            findings.add("GET /api/whoami subject", "is the user name; the subject is the token's sub");
        }
        if (!(whoami.at("tenant") instanceof String tenant) || tenant.isBlank()) {
            findings.add("GET /api/whoami tenant", "is " + whoami.at("tenant") + " where the tenant the service is "
                + "bound to is due (C16.2)");
        }

        findings.assertNoneAdmittingNoDeparture("health answers without a token and asks the database; whoami "
                + "answers the token's subject and only with a token",
            "Serve /q/health through quarkus-smallrye-health with the datasource check, unauthenticated, and "
                + "GET /api/whoami behind authentication with the subject and the tenant (C15.1, C16).");
    }
}
