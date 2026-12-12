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
import ai.kumbuka.guards.probes.KitRealm;
import ai.kumbuka.guards.probes.McpResult;
import ai.kumbuka.guards.probes.ProbeFixture.Role;
import ai.kumbuka.guards.probes.ServiceExtension;
import ai.kumbuka.guards.probes.ServiceUnderTest;
import ai.kumbuka.guards.probes.WireRules;
import ai.kumbuka.guards.statics.Findings;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Map;
import java.util.Set;

/**
 * The idempotency key of {@code create}, on the wire (C10.4, C8.7).
 *
 * <p>A repeat with the same key and the same arguments answers the first
 * result while it stands, as the object stands now; the key on REST
 * ({@code Idempotency-Key}) and on MCP ({@code idempotency_key}) is one key.
 * Other arguments under a spent key are refused with
 * {@code IDEMPOTENCY_KEY_REUSED} 409, with nothing in {@code data} beyond
 * {@code attempted}, and the refusal never repeats the key. A key belongs to the
 * caller that sent it: another caller's key of the same spelling is another
 * key. A key outside 1 to 255 printable ASCII characters is
 * {@code ARGUMENT_INVALID}. Where the object the key produced is gone, the
 * repeat is refused and lays nothing down; that case needs the fixture's
 * {@code remove} and is aborted with its reason where the fixture names none.
 *
 * <p>The expiry after 24 hours needs a clock or the ledger's rows and is not
 * measured here. Admits no declared departure: C10.4 holds for every service.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class IdempotencyProbe {

    private static final String HEADER = "Idempotency-Key";

    @Test
    void a_repeat_answers_the_first_result_and_other_arguments_are_refused(GuardProfile profile,
                                                                          ServiceUnderTest service) {
        Findings findings = Findings.of(profile, IdempotencyProbe.class, "C10.4");
        Caller writer = service.writer();
        String scope = service.fixture().scopes().visible();

        String key = key();
        Bindings first = Bindings.in(scope);
        Answer created = service.rest(writer, Role.CREATE, first).header(HEADER, key).send();
        Answer repeated = service.rest(writer, Role.CREATE, first).header(HEADER, key).send();
        if (created.status() != 201 || created.text("address") == null) {
            throw new AssertionError("the create of the probe fixture with an idempotency key did not lay down an "
                + "object, so " + IdempotencyProbe.class.getSimpleName() + " cannot judge: " + created);
        }
        String address = created.text("address");
        if (repeated.status() != created.status() || !address.equals(repeated.text("address"))
                || !String.valueOf(created.at("conflict_token")).equals(String.valueOf(repeated.at("conflict_token")))) {
            findings.add("REST create repeated under its key", "answered " + repeated + " where the first result "
                + "is due again: " + created.status() + ", " + address);
        }

        Answer other = service.rest(writer, Role.CREATE, Bindings.in(scope)).header(HEADER, key).send();
        reused(findings, "REST create with other arguments under a spent key", other.status() == 409,
            other.map(), other.body(), key, other.toString());

        McpResult overMcp = writer.tool(service.tool(Role.CREATE), withKey(service.arguments(Role.CREATE, first), key));
        if (overMcp.isError() || !address.equals(overMcp.at("address"))) {
            findings.add("MCP create repeated under the key spent on REST", "answered " + overMcp + " where the "
                + "first result is due: the key is one key on both surfaces");
        }

        String mcpKey = key();
        Bindings mcpFirst = Bindings.in(scope);
        McpResult mcpCreated = writer.tool(service.tool(Role.CREATE),
            withKey(service.arguments(Role.CREATE, mcpFirst), mcpKey));
        McpResult mcpRepeated = writer.tool(service.tool(Role.CREATE),
            withKey(service.arguments(Role.CREATE, mcpFirst), mcpKey));
        if (mcpCreated.isError() || mcpRepeated.isError()
                || !String.valueOf(mcpCreated.at("address")).equals(String.valueOf(mcpRepeated.at("address")))) {
            findings.add("MCP create repeated under its key", "answered " + mcpRepeated + " after " + mcpCreated
                + " where the first result is due again");
        }
        McpResult mcpOther = writer.tool(service.tool(Role.CREATE),
            withKey(service.arguments(Role.CREATE, Bindings.in(scope)), mcpKey));
        reused(findings, "MCP create with other arguments under a spent key", mcpOther.isError(),
            mcpOther.structured(), mcpOther.answer().body(), mcpKey, mcpOther.toString());

        if (!mcpCreated.isError()) {
            Bindings standing = mcpFirst.at(String.valueOf(mcpCreated.at("address")));
            Map<String, Object> change = service.arguments(Role.UPDATE, standing.with(Bindings.fresh()));
            change.put("conflict_token", mcpCreated.at("conflict_token"));
            McpResult changed = writer.tool(service.tool(Role.UPDATE), change);
            McpResult afterChange = writer.tool(service.tool(Role.CREATE),
                withKey(service.arguments(Role.CREATE, mcpFirst), mcpKey));
            if (!changed.isError() && (afterChange.isError() || !changed.at("fields").equals(afterChange.at("fields")))) {
                findings.add("MCP create repeated after the object changed", "answered " + afterChange + " where "
                    + "the object as it stands now is due: " + changed.at("fields"));
            }
        }

        Answer second = service.rest(service.as(KitRealm.Identity.SECOND), Role.CREATE, Bindings.in(scope))
            .header(HEADER, key).send();
        if (second.status() != 201 || address.equals(second.text("address"))) {
            findings.add("REST create by another caller under the same key", "answered " + second + " where a new "
                + "object is due: a key belongs to the caller that sent it");
        }

        Answer tooLong = service.rest(writer, Role.CREATE, Bindings.in(scope)).header(HEADER, "k".repeat(256)).send();
        String wrong = WireRules.refusal(tooLong, 400, "ARGUMENT_INVALID");
        if (wrong != null) {
            findings.add("REST create with a key of 256 characters", wrong);
        }

        findings.assertNoneAdmittingNoDeparture("a repeat under a key answers the first result while it stands, and "
                + "other arguments under a spent key are refused as IDEMPOTENCY_KEY_REUSED",
            "Hold each caller's keys in a ledger for 24 hours, answer a repeat with the object as it stands, and "
                + "refuse another call under the key without carrying it out (C10.4).");
    }

    @Test
    void a_repeat_after_the_object_is_gone_is_refused_and_lays_nothing_down(GuardProfile profile,
                                                                            ServiceUnderTest service) {
        Assumptions.assumeTrue(service.fixture().call(Role.REMOVE).isPresent(),
            "the probe fixture names no remove, so whether a repeat after the removal is refused is not measured; "
                + "name the call that removes an object under calls.remove");
        Findings findings = Findings.of(profile, IdempotencyProbe.class, "C10.4");
        Caller writer = service.writer();
        String key = key();
        Bindings bindings = Bindings.in(service.fixture().scopes().visible());
        McpResult created = writer.tool(service.tool(Role.CREATE),
            withKey(service.arguments(Role.CREATE, bindings), key));
        if (created.isError()) {
            throw new AssertionError("the create of the probe fixture with an idempotency key failed, so "
                + IdempotencyProbe.class.getSimpleName() + " cannot judge: " + created);
        }
        String address = String.valueOf(created.at("address"));
        Map<String, Object> remove = service.arguments(Role.REMOVE, bindings.at(address));
        remove.put("conflict_token", created.at("conflict_token"));
        McpResult removed = writer.tool(service.tool(Role.REMOVE), remove);
        if (removed.isError()) {
            throw new AssertionError("the remove of the probe fixture failed, so "
                + IdempotencyProbe.class.getSimpleName() + " cannot judge: " + removed);
        }
        McpResult repeated = writer.tool(service.tool(Role.CREATE),
            withKey(service.arguments(Role.CREATE, bindings), key));
        reused(findings, "MCP create repeated after its object was removed", repeated.isError(),
            repeated.structured(), repeated.answer().body(), key, repeated.toString());
        McpResult read = writer.tool(service.tool(Role.READ), service.arguments(Role.READ, bindings.at(address)));
        if (!read.isError()) {
            findings.add("MCP read after the repeat", "found " + address + " again: the repeat laid the removed "
                + "object down a second time");
        }
        findings.assertNoneAdmittingNoDeparture("a repeat whose object is gone is refused as IDEMPOTENCY_KEY_REUSED "
                + "and carried out never",
            "Refuse a repeat whose first result no longer stands (C10.4).");
    }

    private static String key() {
        return "probe-key-" + Bindings.fresh();
    }

    private static Map<String, Object> withKey(Map<String, Object> arguments, String key) {
        arguments.put("idempotency_key", key);
        return arguments;
    }

    /** The refusal of C8.7: 409, the code, nothing in data beyond attempted, and the key not repeated. */
    @SuppressWarnings("unchecked")
    private static void reused(Findings findings, String what, boolean refused, Map<String, Object> envelope,
                               String text, String key, String shown) {
        if (!refused || !"IDEMPOTENCY_KEY_REUSED".equals(envelope.get("reason"))) {
            findings.add(what, "answered " + shown + " where IDEMPOTENCY_KEY_REUSED 409 is due");
            return;
        }
        if (envelope.get("data") instanceof Map<?, ?> data
                && !Set.of("attempted").containsAll(((Map<String, Object>) data).keySet())) {
            findings.add(what, "carries data " + data.keySet() + " beyond attempted (C8.7)");
        }
        if (text.contains(key)) {
            findings.add(what, "repeats the key the caller sent (DEC-0042)");
        }
    }
}
