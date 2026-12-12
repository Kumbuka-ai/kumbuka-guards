/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import ai.kumbuka.guards.core.GuardProfile;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * The running image of the service a black-box probe measures, as a caller
 * sees it: its address, the identities of the kit realm, its probe fixture,
 * the declaration it serves, and its log, which the container wrote.
 *
 * <p>A probe receives it as a test parameter from {@link ServiceExtension}. It
 * holds no expectation: the probes do.
 */
public final class ServiceUnderTest {

    private final GuardProfile profile;
    private final ProbeFixture fixture;
    private final URI base;
    private final Tokens tokens;
    private final Supplier<String> logs;
    private final Runnable stopDatabase;
    private final Supplier<ServiceDatabase> database;
    private final Supplier<ServiceUnderTest> otherTenant;
    private final Supplier<ServiceUnderTest> again;
    private Map<String, Object> declaration;

    ServiceUnderTest(GuardProfile profile, ProbeFixture fixture, URI base, Tokens tokens, Supplier<String> logs,
                     Runnable stopDatabase, Supplier<ServiceDatabase> database, Supplier<ServiceUnderTest> otherTenant,
                     Supplier<ServiceUnderTest> again) {
        this.profile = Objects.requireNonNull(profile);
        this.fixture = Objects.requireNonNull(fixture);
        this.base = Objects.requireNonNull(base);
        this.tokens = tokens;
        this.logs = logs;
        this.stopDatabase = stopDatabase;
        this.database = database;
        this.otherTenant = otherTenant;
        this.again = again;
    }

    public GuardProfile profile() {
        return profile;
    }

    public ProbeFixture fixture() {
        return fixture;
    }

    /** Where the probe reaches the service from outside its network. */
    public URI base() {
        return base;
    }

    /** A caller holding a real token of {@code identity}. */
    public Caller as(KitRealm.Identity identity) {
        return new Caller(base, tokens.of(identity));
    }

    /** The writer of the kit realm, whom the fixture grants the visible scope. */
    public Caller writer() {
        return as(KitRealm.Identity.WRITER);
    }

    /** A caller without a token. */
    public Caller anonymous() {
        return new Caller(base, null);
    }

    /** The access token of {@code identity}, for a probe that reads one of its claims. */
    public String token(KitRealm.Identity identity) {
        return tokens.of(identity);
    }

    /** The claim {@code name} of a token of {@code identity}. */
    public Object claim(KitRealm.Identity identity, String name) {
        return Tokens.claim(tokens.of(identity), name);
    }

    /** What the service's container has written to its output so far. */
    public String logs() {
        return logs.get();
    }

    /**
     * Stops the database of the service; only a probe that received an
     * isolated service may, since the database of a shared one serves the
     * probes after it.
     */
    public void stopDatabase() {
        if (stopDatabase == null) {
            throw new IllegalStateException("the database of a shared service is not stopped; take the service "
                + "as an @Isolated parameter");
        }
        stopDatabase.run();
    }

    /**
     * The database the image migrated at its start, read from outside the
     * service as the superuser of its container and as the service's roles
     * (see {@link ServiceDatabase}), with the settings of the profile's
     * section {@code Database}.
     */
    public ServiceDatabase database() {
        if (database == null) {
            throw new IllegalStateException("this service offers no access to its database");
        }
        return database.get();
    }

    /**
     * The same image, started a second time on the same database and bound to
     * the other tenant of the kit ({@code {tenant.b}}) and the issuer of its
     * realm, whose member {@link KitRealm.Identity#OTHER} calls it. Started once
     * per service, at the first probe that asks.
     */
    public ServiceUnderTest otherTenant() {
        if (otherTenant == null) {
            throw new IllegalStateException("this service is itself the one bound to the other tenant");
        }
        return otherTenant.get();
    }

    /**
     * The same image, started a second time on the same database, bound as
     * this one: a start against a database the image has migrated already.
     */
    public ServiceUnderTest again() {
        if (again == null) {
            throw new IllegalStateException("this service is itself a second start");
        }
        return again.get();
    }

    /** The reader of the kit realm, whom the fixture grants reading the visible scope alone. */
    public Caller reader() {
        return as(KitRealm.Identity.READER);
    }

    /** The declaration the service serves at {@code GET /api/declaration}, read once as the writer. */
    public synchronized Map<String, Object> declaration() {
        if (declaration == null) {
            Answer answer = writer().get("/api/declaration");
            if (answer.status() != 200 || answer.map().isEmpty()) {
                throw new AssertionError("the service serves no declaration at GET /api/declaration: " + answer);
            }
            declaration = answer.map();
        }
        return declaration;
    }

    /** The scheme of the service's addresses, as its declaration names it. */
    public String scheme() {
        return String.valueOf(declaration().get("scheme"));
    }

    /** Per tool name (the identity of a call), the name of the call on REST, from the declaration. */
    @SuppressWarnings("unchecked")
    public Map<String, String> restNames() {
        Map<String, String> names = new LinkedHashMap<>();
        if (declaration().get("calls") instanceof List<?> calls) {
            for (Object call : calls) {
                if (call instanceof Map<?, ?> map) {
                    names.put(String.valueOf(map.get("identity")), String.valueOf(map.get("rest_name")));
                }
            }
        }
        return names;
    }

    /** The tool of the call that plays {@code role}. */
    public String tool(ProbeFixture.Role role) {
        return fixture.required(role).mcp().tool();
    }

    /** The name of the call that plays {@code role} on REST. */
    public String restName(ProbeFixture.Role role) {
        String tool = tool(role);
        String name = restNames().get(tool);
        if (name == null) {
            throw new AssertionError("the probe fixture names the tool " + tool + " for " + role.key()
                + ", and the declaration declares no call of that identity");
        }
        return name;
    }

    /** The REST request of {@code role}, rendered with {@code bindings}, for {@code caller} to complete. */
    @SuppressWarnings("unchecked")
    public Caller.Request rest(Caller caller, ProbeFixture.Role role, Bindings bindings) {
        ProbeFixture.Rest rest = fixture.required(role).rest();
        Caller.Request request = caller.request(rest.method(), bindings.render(rest.path()));
        rest.query().forEach((name, value) -> request.query(name, bindings.render(value)));
        rest.body().ifPresent(body -> request.json(bindings.render(body)));
        return request;
    }

    /** The REST body of {@code role}, rendered; empty where the call takes none. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> restBody(ProbeFixture.Role role, Bindings bindings) {
        return fixture.required(role).rest().body()
            .map(body -> (Map<String, Object>) bindings.render(body)).orElse(new LinkedHashMap<>());
    }

    /** The MCP arguments of {@code role}, rendered. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> arguments(ProbeFixture.Role role, Bindings bindings) {
        return (Map<String, Object>) bindings.render(fixture.required(role).mcp().arguments());
    }

    /**
     * Creates an object in the visible scope as {@code caller}, over MCP, and
     * returns the answer; fails loud where the create does not succeed, since
     * a probe that needs an object cannot judge without one.
     */
    public Map<String, Object> create(Caller caller, Bindings bindings) {
        McpResult created = caller.tool(tool(ProbeFixture.Role.CREATE),
            arguments(ProbeFixture.Role.CREATE, bindings));
        if (created.isError() || !(created.at("address") instanceof String)) {
            throw new AssertionError("the create of the probe fixture did not lay down an object in "
                + bindings.scope() + ", so the probe cannot judge: " + created);
        }
        return created.structured();
    }

    /** Creates an object in the visible scope as the writer and returns its answer. */
    public Map<String, Object> create() {
        return create(writer(), Bindings.in(fixture.scopes().visible()));
    }
}
