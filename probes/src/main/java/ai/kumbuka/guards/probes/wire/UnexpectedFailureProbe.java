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
import ai.kumbuka.guards.probes.Isolated;
import ai.kumbuka.guards.probes.McpResult;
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
import java.util.regex.Pattern;

/**
 * A failure nobody foresaw is answered as {@code UNEXPECTED_FAILURE} 500 with
 * {@code data.reference}, a fresh UUID that stands in the log once (C8.3).
 *
 * <p>The failure is forced from outside, with no hook in the service: the
 * probe takes a service of its own, lays down an object, reads from the
 * declaration what it calls the read by, and stops the service's database. A read of the object then fails below the surface. On
 * REST it answers 500 in the envelope, naming the call under
 * {@code data.attempted} and the reference under {@code data.reference}; on MCP
 * a tool error of the same form. Each reference stands in one line of the
 * service's output, at ERROR, without a stack frame, and neither the answer
 * nor that line carries the message of the failure, which would name the
 * database the service could not reach.
 *
 * <p>Admits no declared departure: C8.3 holds for every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class UnexpectedFailureProbe {

    /** A fully qualified class name: packages in lower case, then the class. */
    private static final Pattern CLASS_NAME = Pattern.compile("\\b(?:[a-z_][a-z0-9_]*\\.)+[A-Z][A-Za-z0-9_$]*");

    @Test
    void a_failure_below_the_surface_answers_unexpected_failure_with_a_logged_reference(
            GuardProfile profile, @Isolated ServiceUnderTest service) throws InterruptedException {
        Findings findings = Findings.of(profile, UnexpectedFailureProbe.class, "C8.3");
        Caller writer = service.writer();
        Bindings bindings = Bindings.in(service.fixture().scopes().visible());
        Bindings object = bindings.at(String.valueOf(service.create(writer, bindings).get("address")));
        // Read before the stop: where the sign-in needs the database, the declaration is refused after it.
        String restName = service.restName(Role.READ);
        String tool = service.tool(Role.READ);
        Map<String, Object> arguments = service.arguments(Role.READ, object);

        service.stopDatabase();

        Answer overRest = service.rest(writer, Role.READ, object).send();
        String restReference = overRest.text("data.reference");
        if (overRest.status() != 500 || !"UNEXPECTED_FAILURE".equals(overRest.reason())
                || restReference == null || !WireRules.UUID_FORM.matcher(restReference).matches()) {
            findings.add("REST read with the database gone", "answered " + overRest + " where UNEXPECTED_FAILURE 500 "
                + "with a fresh UUID under data.reference is due");
        }
        if (!restName.equals(overRest.at("data.attempted"))) {
            findings.add("REST read with the database gone", "names the call " + overRest.at("data.attempted")
                + " where " + restName + " is due under data.attempted");
        }
        McpResult overMcp = writer.tool(tool, arguments);
        Object mcpReference = overMcp.at("data.reference");
        if (!"UNEXPECTED_FAILURE".equals(overMcp.reason()) || !(mcpReference instanceof String reference)
                || !WireRules.UUID_FORM.matcher(reference).matches() || reference.equals(restReference)) {
            findings.add("MCP read with the database gone", "answered " + overMcp + " where a tool error "
                + "UNEXPECTED_FAILURE with a fresh UUID of its own under data.reference is due");
        }
        for (String answer : List.of(overRest.body(), overMcp.answer().body())) {
            if (answer.contains("Exception") || answer.contains("\tat ")) {
                findings.add("the answer to a read with the database gone", "carries what failed: " + answer);
            }
        }

        Thread.sleep(500);
        List<String> lines = service.logs().lines().toList();
        Map<String, String> references = new LinkedHashMap<>();
        if (restReference != null && WireRules.UUID_FORM.matcher(restReference).matches()) {
            references.put("REST", restReference);
        }
        if (mcpReference instanceof String reference && WireRules.UUID_FORM.matcher(reference).matches()) {
            references.put("MCP", reference);
        }
        for (Map.Entry<String, String> logged : references.entrySet()) {
            List<String> carrying = lines.stream().filter(line -> line.contains(logged.getValue())).toList();
            if (carrying.size() != 1) {
                findings.add("the log of the " + logged.getKey() + " failure", "carries the reference "
                    + logged.getValue() + " in " + carrying.size() + " lines where one is due");
                continue;
            }
            String line = carrying.get(0);
            if (!line.contains("ERROR")) {
                findings.add("the log of the " + logged.getKey() + " failure", "carries the reference at another "
                    + "level than ERROR: " + line);
            }
            int at = lines.indexOf(line);
            if (at + 1 < lines.size() && lines.get(at + 1).startsWith("\tat ")) {
                findings.add("the log of the " + logged.getKey() + " failure", "prints a stack trace after the "
                    + "line of the reference; the line names the class names of the failure only (C13.2)");
            }
            if (carriesTheMessage(line)) {
                findings.add("the log of the " + logged.getKey() + " failure", "carries the message of the failure: "
                    + line);
            }
        }

        findings.assertNoneAdmittingNoDeparture("a failure nobody foresaw answers UNEXPECTED_FAILURE 500 with a "
                + "reference that stands in the log once",
            "Catch everything that is no WebApplicationException in each adapter's catch-all, answer "
                + "UNEXPECTED_FAILURE with a fresh UUID under data.reference, and log it once at ERROR with the "
                + "class names of the failure, never its message (C8.3, C13.2).");
    }

    /**
     * Whether a log line carries the message of a failure that lost its
     * database: the JDBC address, or the words of a refused connection. Read
     * with the class names taken out, which C8.3 and C13.2 have the line name:
     * a class such as {@code org.hibernate.exception.JDBCConnectionException}
     * names what failed and carries no message, while
     * {@code Connection to db:5432 refused} is a message wherever it stands.
     */
    static boolean carriesTheMessage(String line) {
        String text = CLASS_NAME.matcher(line).replaceAll("");
        return text.contains("jdbc:") || text.contains("Connection") || text.contains("refused");
    }
}
