/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes.wire;

import ai.kumbuka.guards.core.DeclaredException;
import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.probes.Answer;
import ai.kumbuka.guards.probes.Caller;
import ai.kumbuka.guards.probes.KitRealm;
import ai.kumbuka.guards.probes.ServiceExtension;
import ai.kumbuka.guards.probes.ServiceUnderTest;
import ai.kumbuka.guards.probes.WireRules;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.declaration.DeclarationShape;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Who reads the declaration, where, and in which shape (C5.1, C5.2, C5.3 to
 * C5.5, C3.2).
 *
 * <p>A valid token of the kit realm with no role reads the declaration at
 * {@code GET /api/declaration}, with {@code ETag} equal to its version in
 * quotes; the version is {@code sha256:} and 64 hex digits and stays the same
 * between two reads. No token reads nothing but the protocol's challenge. The
 * declaration is served at that path and at no other, and a path below it is
 * refused as {@code ADDRESS_MALFORMED} before any route, because
 * {@code declaration} is never a scope. What is served passes the kit's schema
 * of the declaration ({@code DeclarationShape.violations}).
 *
 * <p>Departures: C5.1 names a transitional second path of one service, so a
 * further path that serves the declaration may be declared, as
 * {@code GET <path>} with its reason; nothing else is admitted.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class DeclarationAccessProbe {

    private static final String PATH = "/api/declaration";
    private static final Pattern VERSION = Pattern.compile("sha256:[0-9a-f]{64}");

    /** Paths at which the declaration is not served; served at one, it is a finding. */
    static final List<String> ELSEWHERE = List.of("/api", "/mcp/declaration", "/declaration",
        "/mcp/api/declaration", "/api/declaration.json", "/api/declaration/" + WireRules.MARK + "/1");

    @Test
    void a_token_without_a_role_reads_the_declaration_at_its_one_path(GuardProfile profile, ServiceUnderTest service) {
        Findings findings = Findings.of(profile, DeclarationAccessProbe.class, "C5.1, C5.2");
        for (DeclaredException declared : profile.exceptionsFor(DeclarationAccessProbe.class.getSimpleName())) {
            if (!declared.target().startsWith("GET /")) {
                throw new AssertionError(DeclarationAccessProbe.class.getSimpleName() + " admits a departure only for "
                    + "a further path that serves the declaration, written GET <path> (C5.1); the profile declares "
                    + "one for '" + declared.target() + "'. Remove it");
            }
        }
        Caller roleless = service.as(KitRealm.Identity.ROLELESS);

        Answer read = roleless.get(PATH);
        String version = read.text("version");
        if (read.status() != 200 || version == null) {
            findings.add("GET " + PATH + " with a token without a role", "answered " + read + " where the "
                + "declaration is due: it needs a valid platform token and no role (C5.2)");
        } else {
            if (!VERSION.matcher(version).matches()) {
                findings.add("GET " + PATH + " version", "is " + version + " where sha256: and 64 hex digits are due "
                    + "(C5.3)");
            }
            if (!("\"" + version + "\"").equals(read.header("ETag"))) {
                findings.add("GET " + PATH + " ETag", "is " + read.header("ETag") + " where the version in quotes, \""
                    + version + "\", is due (C5.1)");
            }
            if (!version.equals(roleless.get(PATH).text("version"))) {
                findings.add("GET " + PATH + " read twice", "changed its version between two reads of one "
                    + "declaration");
            }
            for (String violation : DeclarationShape.violations(read.map())) {
                int colon = violation.indexOf(": ");
                findings.add("GET " + PATH + " " + violation.substring(0, colon), violation.substring(colon + 2)
                    + " (C5.3 to C5.5)");
            }
        }

        Answer anonymous = service.anonymous().get(PATH);
        if (anonymous.status() != 401 || anonymous.header("WWW-Authenticate") == null
                || !anonymous.header("WWW-Authenticate").startsWith("Bearer") || anonymous.body().contains("shape_version")) {
            findings.add("GET " + PATH + " without a token", "answered " + anonymous + " where the protocol's "
                + "challenge, 401 with WWW-Authenticate: Bearer and no declaration, is due (C5.2)");
        }

        for (String path : ELSEWHERE) {
            Answer other = roleless.get(path);
            if (other.body().contains("shape_version")) {
                findings.add("GET " + path, "serves the declaration, which is served at " + PATH + " and nowhere else "
                    + "(C5.1)");
            }
        }
        Answer below = roleless.get(PATH + "/" + WireRules.MARK);
        String wrong = WireRules.refusal(below, 400, "ADDRESS_MALFORMED");
        if (wrong != null) {
            findings.add("GET " + PATH + "/" + WireRules.MARK, wrong + ": declaration is never a scope (C3.2)");
        }

        findings.assertNone("the declaration is served at GET /api/declaration alone, to any valid token, with ETag "
                + "equal to its version, in the shape of C5.3 to C5.5",
            "Serve the declaration at GET /api/declaration only, behind authentication and no role, with ETag "
                + "\"<version>\" (C5.1, C5.2).");
    }
}
