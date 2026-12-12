/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes;

import ai.kumbuka.guards.core.GuardProfile;
import org.testcontainers.containers.Container;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.output.ToStringConsumer;
import org.testcontainers.images.builder.ImageFromDockerfile;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Starts the service of a black-box probe from its profile and probe fixture,
 * and keeps it for the probes after it.
 *
 * <p>One network, one Keycloak per audience and writer roles, and one PostgreSQL 16 serve every
 * service of the run; each service gets a database of its own, the SQL of its
 * probe fixture, and its environment from the profile. A service is started
 * once per profile and image and reused by every probe against the same
 * profile; at most {@value #KEPT} run at a time, the longest unused is stopped.
 * An isolated service, for a probe that stops its database, gets a database
 * container of its own and is stopped after the probe. An attempt, for a probe
 * that measures the start itself, gets a database container of its own, lets
 * the probe prepare that database before the image starts, and reports a start
 * that fails instead of throwing.
 */
public final class Environments {

    static final int KEPT = 2;

    private static final AtomicInteger COUNTER = new AtomicInteger();
    private static final Map<String, GenericContainer<?>> KEYCLOAKS = new HashMap<>();
    private static final Map<String, String> IMAGES = new HashMap<>();
    private static final LinkedHashMap<String, Running> SERVICES = new LinkedHashMap<>(16, 0.75f, true);
    private static Network network;
    private static PostgreSQLContainer database;

    private Environments() {
    }

    /** A service as the profile describes it, started once and shared by the probes of the run. */
    public static synchronized ServiceUnderTest shared(GuardProfile profile, ProbeFixture fixture) {
        ServiceSettings settings = ServiceSettings.of(profile);
        String image = image(settings);
        String key = image + "|" + settings.environment() + "|" + settings.audience() + "|" + settings.writerRoles()
            + "|" + settings.readerRoles() + "|" + fixture.resource()
            + "|" + fixture.database();
        Running running = SERVICES.get(key);
        if (running == null) {
            while (SERVICES.size() >= KEPT) {
                Iterator<Running> eldest = SERVICES.values().iterator();
                eldest.next().close();
                eldest.remove();
            }
            running = start(settings, image, fixture, false, null, null).running();
            SERVICES.put(key, running);
        }
        return running.view(profile, fixture);
    }

    /** A service with a database container of its own, which the caller closes after the probe. */
    public static synchronized OwnService isolated(GuardProfile profile, ProbeFixture fixture) {
        ServiceSettings settings = ServiceSettings.of(profile);
        Running running = start(settings, image(settings), fixture, true, null, null).running();
        return new OwnService(running, running.view(profile, fixture));
    }

    /**
     * What a probe does to the database of an attempt before the image starts,
     * as the superuser, after the SQL of the probe fixture's {@code before}.
     */
    @FunctionalInterface
    public interface Prelude {
        void before(ServiceDatabase database) throws java.sql.SQLException;
    }

    /**
     * Starts the image against a database container of its own, prepared by
     * {@code prelude}, and reports what happened: the service where it became
     * ready, the failure and the container's output where it did not. The
     * caller closes it.
     */
    public static synchronized Attempt attempt(GuardProfile profile, ProbeFixture fixture, Prelude prelude) {
        ServiceSettings settings = ServiceSettings.of(profile);
        Started started = start(settings, image(settings), fixture, true, prelude == null ? database -> { } : prelude,
            DatabaseSettings.of(profile));
        return new Attempt(started.running(), started.running() == null ? null
            : started.running().view(profile, fixture), started.failure(), started.database(profile));
    }

    /**
     * A start the probe measured: {@code service} where the image became ready,
     * otherwise null and {@code failure} the reason with the container's output;
     * {@code database} the database the image was started against, in either case.
     */
    public record Attempt(Running running, ServiceUnderTest service, String failure, ServiceDatabase database)
            implements AutoCloseable {

        public boolean ready() {
            return service != null;
        }

        @Override
        public void close() {
            if (running != null) {
                running.close();
            } else {
                database.close();
            }
        }
    }

    /** An isolated service and what closes it. */
    public record OwnService(Running running, ServiceUnderTest service) implements AutoCloseable {

        @Override
        public void close() {
            running.close();
        }
    }

    // ---------------------------------------------------------------------

    private static String image(ServiceSettings settings) {
        if (settings.dockerfile().isEmpty()) {
            return settings.image();
        }
        Path dockerfile = settings.dockerfile().get().toAbsolutePath().normalize();
        Path context = settings.context().orElseThrow().toAbsolutePath().normalize();
        String key = settings.image() + "|" + dockerfile + "|" + context;
        return IMAGES.computeIfAbsent(key, k -> build(settings.image(), dockerfile, context));
    }

    /** Builds the image under a tag unique to this run, so that two runs on one host never share it. */
    private static String build(String name, Path dockerfile, Path context) {
        if (!Files.isRegularFile(dockerfile)) {
            throw new IllegalStateException("settings.Image.dockerfile names " + dockerfile + ", which is no file");
        }
        if (!Files.isDirectory(context)) {
            throw new IllegalStateException("settings.Image.context names " + context + ", which is no directory; "
                + "build the module before the probes run");
        }
        String tagged = name + "-" + Bindings.fresh().substring(1);
        try {
            return new ImageFromDockerfile(tagged, true)
                .withFileFromPath(".", context)
                .withFileFromPath("Dockerfile", dockerfile)
                .get();
        } catch (RuntimeException e) {
            throw new IllegalStateException("the image " + tagged + " cannot be built from " + dockerfile + ": "
                + e.getMessage(), e);
        }
    }

    private static Network network() {
        if (network == null) {
            network = Network.newNetwork();
        }
        return network;
    }

    private static GenericContainer<?> keycloak(String audience, List<String> writerRoles, List<String> readerRoles) {
        return KEYCLOAKS.computeIfAbsent(audience + "|" + writerRoles + "|" + readerRoles, key -> {
            GenericContainer<?> keycloak = KitContainers.keycloak(network(), audience, writerRoles, readerRoles);
            keycloak.start();
            return keycloak;
        });
    }

    private static PostgreSQLContainer database() {
        if (database == null) {
            database = KitContainers.postgres(network(), KitContainers.DATABASE_ALIAS);
            database.start();
        }
        return database;
    }

    /** What a start left: the running service, or the failure; and the database it was started against. */
    private record Started(Running running, String failure, PostgreSQLContainer postgres, String name,
                           boolean ownDatabase) {

        ServiceDatabase database(GuardProfile profile) {
            return Environments.database(profile, postgres, name, ownDatabase);
        }
    }

    /**
     * Starts the service. Where {@code prelude} is null, a start that fails
     * throws; otherwise the failure is returned, and the probe judges it.
     */
    private static Started start(ServiceSettings settings, String image, ProbeFixture fixture, boolean isolated,
                                 Prelude prelude, DatabaseSettings databaseSettings) {
        int n = COUNTER.incrementAndGet();
        GenericContainer<?> keycloak = keycloak(settings.audience(), settings.writerRoles(), settings.readerRoles());
        PostgreSQLContainer postgres;
        String alias;
        String name;
        if (isolated) {
            alias = KitContainers.DATABASE_ALIAS + "-" + n;
            postgres = KitContainers.postgres(network(), alias);
            postgres.start();
            name = postgres.getDatabaseName();
        } else {
            postgres = database();
            alias = KitContainers.DATABASE_ALIAS;
            name = "probe_" + n;
            create(postgres, name);
        }
        Map<String, String> values = values(settings, postgres, alias, name);
        Placeholders placeholders = Placeholders.of(values);
        for (String file : fixture.database().before()) {
            execute(postgres, name, file, placeholders.resolve(file, read(file)));
        }
        if (prelude != null) {
            ServiceDatabase prepared = new ServiceDatabase(outside(postgres, name), postgres.getUsername(),
                postgres.getPassword(), databaseSettings);
            try {
                prelude.before(prepared);
            } catch (java.sql.SQLException e) {
                postgres.stop();
                throw new IllegalStateException("the probe could not prepare the database before the start: "
                    + e.getMessage(), e);
            }
        }
        Map<String, String> environment = environment(settings, placeholders);
        ToStringConsumer output = new ToStringConsumer();
        GenericContainer<?> service = KitContainers.service(image, network(), "service-" + n, environment)
            .withLogConsumer(output);
        try {
            service.start();
        } catch (RuntimeException e) {
            String logs = output.toUtf8String();
            service.stop();
            String failure = "the image " + image + " did not become ready with the environment of the profile: "
                + e.getMessage() + "\nIts output:\n" + tail(logs);
            if (prelude == null) {
                if (isolated) {
                    postgres.stop();
                }
                throw new IllegalStateException(failure, e);
            }
            return new Started(null, failure, postgres, name, true);
        }
        for (String file : fixture.database().after()) {
            execute(postgres, name, file, placeholders.resolve(file, read(file)));
        }
        URI base = URI.create("http://" + service.getHost() + ":" + service.getMappedPort(KitContainers.SERVICE_PORT));
        Tokens tokens = new Tokens("http://" + keycloak.getHost() + ":" + keycloak.getMappedPort(8080));
        Running running = new Running(service, isolated ? postgres : null, postgres, name, base, tokens, output,
            image, settings, values);
        return new Started(running, null, postgres, name, isolated);
    }

    /** The values of the placeholders for a service whose database is {@code name} in {@code postgres}. */
    private static Map<String, String> values(ServiceSettings settings, PostgreSQLContainer postgres, String alias,
                                              String name) {
        Map<String, String> values = new LinkedHashMap<>(Placeholders.realm());
        values.put("database.jdbc-url", "jdbc:postgresql://" + alias + ":5432/" + name);
        values.put("database.host", alias);
        values.put("database.port", "5432");
        values.put("database.name", name);
        values.put("database.username", postgres.getUsername());
        values.put("database.password", postgres.getPassword());
        values.put("oidc.issuer", KitContainers.issuer(KitRealm.REALM));
        values.put("oidc.audience", settings.audience());
        return values;
    }

    private static Map<String, String> environment(ServiceSettings settings, Placeholders placeholders) {
        Map<String, String> environment = new LinkedHashMap<>();
        settings.environment().forEach((variable, value) ->
            environment.put(variable, placeholders.resolve("settings.Environment." + variable, value)));
        return environment;
    }

    /** Where the probe reaches the database {@code name} from outside the network. */
    private static String outside(PostgreSQLContainer postgres, String name) {
        return "jdbc:postgresql://" + postgres.getHost() + ":" + postgres.getMappedPort(5432) + "/" + name;
    }

    private static ServiceDatabase database(GuardProfile profile, PostgreSQLContainer postgres, String name,
                                            boolean ownDatabase) {
        ServiceDatabase database = new ServiceDatabase(outside(postgres, name), postgres.getUsername(),
            postgres.getPassword(), DatabaseSettings.of(profile));
        return ownDatabase ? database.stoppedWith(postgres::stop) : database;
    }

    /** A started service and what it needs to be measured and stopped. */
    public static final class Running {

        private final GenericContainer<?> service;
        private final PostgreSQLContainer ownDatabase;
        private final PostgreSQLContainer postgres;
        private final String name;
        private final URI base;
        private final Tokens tokens;
        private final ToStringConsumer output;
        private final String image;
        private final ServiceSettings settings;
        private final Map<String, String> values;
        private Running otherTenant;
        private Running again;

        private Running(GenericContainer<?> service, PostgreSQLContainer ownDatabase, PostgreSQLContainer postgres,
                        String name, URI base, Tokens tokens, ToStringConsumer output, String image,
                        ServiceSettings settings, Map<String, String> values) {
            this.service = service;
            this.ownDatabase = ownDatabase;
            this.postgres = postgres;
            this.name = name;
            this.base = base;
            this.tokens = tokens;
            this.output = output;
            this.image = image;
            this.settings = settings;
            this.values = values;
        }

        ServiceUnderTest view(GuardProfile profile, ProbeFixture fixture) {
            return new ServiceUnderTest(profile, fixture, base, tokens, output::toUtf8String,
                ownDatabase == null ? null : ownDatabase::stop,
                () -> Environments.database(profile, postgres, name, false),
                () -> sibling(profile, fixture, true), () -> sibling(profile, fixture, false));
        }

        /**
         * A second container of the same image on the same database. Bound to the
         * other tenant of the kit and the issuer of its realm where
         * {@code otherTenantOf} holds -- the profile's environment resolved with
         * {@code {tenant.a}} and {@code {tenant.b}} exchanged -- and bound as the
         * first otherwise. Started once each, at the first probe that asks.
         */
        private ServiceUnderTest sibling(GuardProfile profile, ProbeFixture fixture, boolean otherTenantOf) {
            synchronized (Environments.class) {
                Running sibling = otherTenantOf ? otherTenant : again;
                if (sibling == null) {
                    Map<String, String> resolved = new LinkedHashMap<>(values);
                    if (otherTenantOf) {
                        resolved.put("tenant.a", values.get("tenant.b"));
                        resolved.put("tenant.b", values.get("tenant.a"));
                        resolved.put("oidc.issuer", KitContainers.issuer(KitRealm.OTHER_REALM));
                    }
                    ToStringConsumer output = new ToStringConsumer();
                    GenericContainer<?> container = KitContainers.service(image, network(),
                        "service-" + COUNTER.incrementAndGet(), environment(settings, Placeholders.of(resolved)))
                        .withLogConsumer(output);
                    try {
                        container.start();
                    } catch (RuntimeException e) {
                        container.stop();
                        throw new IllegalStateException("the image " + image + " did not become ready a second time "
                            + "on the same database" + (otherTenantOf ? ", bound to the other tenant of the kit" : "")
                            + ": " + e.getMessage() + "\nIts output:\n" + tail(output.toUtf8String()), e);
                    }
                    URI siblingBase = URI.create("http://" + container.getHost() + ":"
                        + container.getMappedPort(KitContainers.SERVICE_PORT));
                    sibling = new Running(container, null, postgres, name, siblingBase, tokens, output, image,
                        settings, resolved);
                    if (otherTenantOf) {
                        otherTenant = sibling;
                    } else {
                        again = sibling;
                    }
                }
                return new ServiceUnderTest(profile, fixture, sibling.base, tokens, sibling.output::toUtf8String,
                    null, () -> Environments.database(profile, postgres, name, false), null, null);
            }
        }

        void close() {
            if (otherTenant != null) {
                otherTenant.close();
            }
            if (again != null) {
                again.close();
            }
            service.stop();
            if (ownDatabase != null) {
                ownDatabase.stop();
            }
        }
    }

    /** Creates the database {@code name} with the container's own client, as its owner. */
    private static void create(PostgreSQLContainer postgres, String name) {
        run(postgres, "the database " + name + " cannot be created", "createdb", "-U", postgres.getUsername(), name);
    }

    /**
     * Runs the SQL file {@code file}, its placeholders resolved, in {@code database}
     * with the container's own client, as the owner of the database; stops at the
     * first error.
     */
    private static void execute(PostgreSQLContainer postgres, String database, String file, String text) {
        String inside = "/tmp/probe-fixture-" + COUNTER.incrementAndGet() + ".sql";
        postgres.copyFileToContainer(Transferable.of(text), inside);
        run(postgres, "the SQL file " + file + " of the probe fixture failed in " + database, "psql", "-U",
            postgres.getUsername(), "-d", database, "-v", "ON_ERROR_STOP=1", "-q", "-f", inside);
    }

    private static void run(PostgreSQLContainer postgres, String failure, String... command) {
        try {
            Container.ExecResult result = postgres.execInContainer(command);
            if (result.getExitCode() != 0) {
                throw new IllegalStateException(failure + ": " + result.getStderr().strip());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(failure, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(failure, e);
        }
    }

    private static String read(String resource) {
        URL url = ProbeFixtures.locate(resource);
        if (url == null) {
            throw new IllegalStateException("the SQL file " + resource + " is not on the class path");
        }
        try (InputStream in = url.openStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String tail(String logs) {
        List<String> lines = logs.lines().toList();
        return String.join("\n", lines.subList(Math.max(0, lines.size() - 60), lines.size()));
    }
}
