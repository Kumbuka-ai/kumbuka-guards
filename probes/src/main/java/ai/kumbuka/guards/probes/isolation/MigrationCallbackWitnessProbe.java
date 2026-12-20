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
import ai.kumbuka.guards.probes.Environments;
import ai.kumbuka.guards.probes.KitRealm;
import ai.kumbuka.guards.probes.ServiceDatabase;
import ai.kumbuka.guards.probes.ServiceExtension;
import ai.kumbuka.guards.probes.ServiceUnderTest;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.SourceTree;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Every migration runs with the tenant bound, so that a migration carrying DML
 * meets the policies as the service does (C18.1, {@code TenantMigrationCallback}
 * on {@code BEFORE_EACH_MIGRATE}; C19.4).
 *
 * <p>Witnessed from outside the image: before the image starts against a
 * database container of its own, the probe installs an event trigger that
 * records, for every DDL command, the role that ran it, the value the binding
 * variable held in its transaction, the statement as the migration tool sent
 * it and the transaction. After the start, every command the migrator ran
 * inside a migration -- the creation of the schemas and of the migration
 * history aside, which the migration tool runs before any migration -- saw the
 * tenant the service is bound to ({@code {tenant.a}}). At least one such
 * command is witnessed, or nothing is measured.
 *
 * <p>A command that saw another value is found at the migration it ran in:
 * the one file of the migration lines ({@code settings.SourceTree.migrationLines})
 * whose text holds every statement of the command's transaction, comments and
 * runs of white space aside and a placeholder of the migration tool
 * ({@code ${runtime}}) standing for any run of characters without white space,
 * quote, comma, parenthesis or semicolon, named by its path relative to the
 * module directory with forward slashes
 * ({@code src/main/resources/db/migration/V3__grants.sql}). An edition
 * module whose image composes the migrations of the core, which lie in a
 * library on its class path, names their location under
 * {@code settings.SourceTree.composedMigrationLines}
 * ({@code classpath:db/migration}); the files there take part in the search
 * too, each named {@code classpath:<line>/<file>}
 * ({@code classpath:db/migration/V9__example.sql}), so that an applied core
 * migration that unbinds the tenant in its own text can stand there as a
 * departure with the same reason as in the core. A library is read where its
 * JAR carries directory entries for the location, as a JAR built with Maven
 * does; a location whose files lie only in a JAR without them is refused,
 * naming the key. Where no single file holds
 * them all -- a placeholder whose value is no such run, a Java migration, a
 * group of migrations in one transaction, a migration that is no file of the
 * module and of no composed migration line -- the command is found at
 * {@code migrations}.
 *
 * <p>A departure may be declared for a file of the migration lines or of the
 * composed migration lines, and for nothing else (C18.1): an applied
 * migration that unbinds the tenant inside its own text cannot be corrected,
 * because an applied migration is never changed, so it stands as a declared
 * departure named by its file, and admits only the commands that ran without
 * the binding inside that migration. A command without the binding in a
 * migration not declared stays a finding, whether the file is the module's or
 * the core's, and so does one found at {@code migrations}, whatever the
 * profile declares; a departure for any target that is no {@code .sql} file
 * under a migration line or a composed migration line is reported as not
 * admissible, and a declared migration that shows no command without the
 * binding as stale. The form of the target is the one of
 * {@code EnterpriseCatalogueAbsenceProbe}: a bare file name names a migration
 * only under the line {@code module:.}.
 */
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith({GuardProfileExtension.class, ServiceExtension.class})
public final class MigrationCallbackWitnessProbe {

    /** The target of what no single migration holds, and of a start without a witnessed command. */
    static final String MIGRATIONS = "migrations";

    private static final Pattern BLOCK_COMMENT = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);
    private static final Pattern LINE_COMMENT = Pattern.compile("--[^\\n]*");
    private static final Pattern WHITE_SPACE = Pattern.compile("\\s+");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{[^}]*}");
    private static final char STANDS_FOR_A_VALUE = '\u0000';

    @Test
    void every_migration_runs_with_the_tenant_bound(GuardProfile profile, ServiceUnderTest service) {
        Findings findings = Findings.of(profile, MigrationCallbackWitnessProbe.class, "C18.1");
        boolean declares = !profile.exceptionsFor(MigrationCallbackWitnessProbe.class.getSimpleName()).isEmpty();
        Map<String, String> migrations = new TreeMap<>();
        List<String> lines = List.of();
        List<String> composed = List.of();
        try (Environments.Attempt witnessed = Environments.attempt(profile, service.fixture(),
                database -> database.asSuperuser(connection -> {
                    database.installWitness(connection);
                    return null;
                }))) {
            if (!witnessed.ready()) {
                findings.add("start with the witness", "the image did not become ready: " + witnessed.failure());
            } else {
                ServiceDatabase database = witnessed.database();
                String history = database.settings().history();
                Set<String> installers = database.asSuperuser(database::installers);
                List<ServiceDatabase.Witnessed> commands = database.asSuperuser(ServiceDatabase::witnessed).stream()
                    .filter(command -> installers.contains(command.role()))
                    .filter(command -> !"CREATE SCHEMA".equals(command.commandTag()))
                    .filter(command -> command.objectIdentity() == null || !command.objectIdentity().contains(history))
                    .toList();
                if (commands.isEmpty()) {
                    findings.add(MIGRATIONS, "no DDL command of a migration was witnessed, run by " + installers
                        + ", so the binding is not measured");
                }
                boolean unbound = commands.stream().anyMatch(command -> !KitRealm.TENANT_A.equals(command.binding()));
                SourceTree tree = SourceTree.of(profile);
                if ((unbound || declares) && tree.carriesMigrationLines()) {
                    Path module = tree.module();
                    migrations.putAll(migrations(module, tree.migrationLines()));
                    lines = tree.migrationLines().stream().map(line -> prefix(target(module, line))).toList();
                }
                if (unbound || declares) {
                    migrations.putAll(tree.composedMigrations());
                    composed = tree.composedMigrationLines().stream().map(line -> line + "/").toList();
                }
                judge(findings, commands, database.settings().binding(), migrations);
            }
        }
        verdict(findings, lines, composed);
    }

    /**
     * Records every command of {@code commands}, the DDL the migrator ran
     * inside the migrations, that saw another value of {@code binding} than
     * the tenant the service is bound to, at the migration it ran in: the one
     * file of {@code migrations} (its text by its target) whose text holds
     * every statement of the command's transaction, else {@link #MIGRATIONS}.
     */
    static void judge(Findings findings, List<ServiceDatabase.Witnessed> commands, String binding,
                      Map<String, String> migrations) {
        Map<String, String> texts = new TreeMap<>();
        migrations.forEach((target, text) -> texts.put(target,
            PLACEHOLDER.matcher(normalised(text)).replaceAll(String.valueOf(STANDS_FOR_A_VALUE))));
        Map<Long, List<ServiceDatabase.Witnessed>> transactions = commands.stream()
            .collect(Collectors.groupingBy(ServiceDatabase.Witnessed::transaction, LinkedHashMap::new,
                Collectors.toList()));
        Map<String, Map<String, List<ServiceDatabase.Witnessed>>> found = new LinkedHashMap<>();
        transactions.forEach((transaction, together) -> {
            List<ServiceDatabase.Witnessed> unbound = together.stream()
                .filter(command -> !KitRealm.TENANT_A.equals(command.binding()))
                .toList();
            if (unbound.isEmpty()) {
                return;
            }
            List<String> holders = holders(texts, together);
            String target = holders.size() == 1 ? holders.get(0) : MIGRATIONS + "#" + transaction;
            unbound.forEach(command -> found.computeIfAbsent(target, t -> new TreeMap<>())
                .computeIfAbsent(String.valueOf(command.binding()), b -> new ArrayList<>()).add(command));
        });
        found.forEach((target, byBinding) -> byBinding.forEach((value, unbound) -> {
            boolean held = !target.startsWith(MIGRATIONS + "#");
            findings.add(held ? target : MIGRATIONS, unbound.size() + " DDL commands of the migrations ran with "
                + binding + " = '" + value + "' where the tenant " + KitRealm.TENANT_A + " is bound"
                + (held ? "" : " in a transaction whose statements no single file of the migration lines holds")
                + ", among them " + unbound.get(0).commandTag() + " " + unbound.get(0).objectIdentity());
        }));
    }

    /** The verdict over {@code findings} for a module without composed migration lines. */
    static void verdict(Findings findings, List<String> lines) {
        verdict(findings, lines, List.of());
    }

    /**
     * The verdict over {@code findings}; {@code lines} are the migration lines
     * of the module, each relative to the module directory and ended by a
     * slash, or empty for the module directory itself, and {@code composed}
     * the composed migration lines, each {@code classpath:<path>} ended by a
     * slash. A departure is admissible for a {@code .sql} file under one of
     * them.
     */
    static void verdict(Findings findings, List<String> lines, List<String> composed) {
        findings.assertNone("every migration runs with the tenant bound",
            "Register TenantMigrationCallback in quarkus.flyway.callbacks and bind the tenant transaction-local on "
                + "BEFORE_EACH_MIGRATE (C18.1, C19.4); a migration that unbinds the tenant in its own text is "
                + "changed while it is not yet applied.",
            target -> target.endsWith(".sql")
                && (lines.stream().anyMatch(target::startsWith) || composed.stream().anyMatch(target::startsWith)),
            "C18.1 admits a departure only for an applied migration that unbinds the tenant in its own text, named "
                + "by its path relative to the module directory under a migration line, or by "
                + "classpath:<line>/<file> under a composed migration line, and every other migration is held to "
                + "the rule");
    }

    /** The targets of {@code texts} whose text holds every statement of {@code together}. */
    private static List<String> holders(Map<String, String> texts, List<ServiceDatabase.Witnessed> together) {
        List<String> statements = together.stream()
            .map(command -> command.statement() == null ? "" : normalised(command.statement()))
            .distinct()
            .toList();
        if (statements.contains("")) {
            return List.of();
        }
        return texts.entrySet().stream()
            .filter(text -> statements.stream().allMatch(statement -> holds(text.getValue(), statement)))
            .map(Map.Entry::getKey)
            .toList();
    }

    /**
     * Whether {@code text}, in which {@link #STANDS_FOR_A_VALUE} marks a
     * placeholder, holds {@code statement} where some value stands in for each
     * placeholder.
     */
    static boolean holds(String text, String statement) {
        if (text.indexOf(STANDS_FOR_A_VALUE) < 0) {
            return text.contains(statement);
        }
        for (int start = 0; start < text.length(); start++) {
            if (matchesAt(text, start, statement, 0)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesAt(String text, int at, String statement, int from) {
        int i = at;
        int j = from;
        while (j < statement.length()) {
            if (i >= text.length()) {
                return false;
            }
            char expected = text.charAt(i);
            if (expected == STANDS_FOR_A_VALUE) {
                for (int end = j; ; end++) {
                    if (matchesAt(text, i + 1, statement, end)) {
                        return true;
                    }
                    if (end >= statement.length() || !inValue(statement.charAt(end))) {
                        return false;
                    }
                }
            }
            if (expected != statement.charAt(j)) {
                return false;
            }
            i++;
            j++;
        }
        return true;
    }

    /** Whether {@code c} may stand in the value of a placeholder. */
    private static boolean inValue(char c) {
        return !Character.isWhitespace(c) && "'\";,()".indexOf(c) < 0;
    }

    /** {@code sql} without its comments, its runs of white space as one blank and without a closing semicolon. */
    static String normalised(String sql) {
        String text = LINE_COMMENT.matcher(BLOCK_COMMENT.matcher(sql).replaceAll(" ")).replaceAll(" ");
        text = WHITE_SPACE.matcher(text).replaceAll(" ").strip();
        while (text.endsWith(";")) {
            text = text.substring(0, text.length() - 1).strip();
        }
        return text;
    }

    /** The text of every {@code .sql} file under {@code lines}, by its target. */
    private static Map<String, String> migrations(Path module, List<Path> lines) {
        Map<String, String> migrations = new TreeMap<>();
        for (Path line : lines) {
            try (Stream<Path> files = Files.walk(line)) {
                files.filter(file -> file.toString().endsWith(".sql") && Files.isRegularFile(file))
                    .forEach(file -> migrations.put(target(module, file), SourceTree.text(file)));
            } catch (IOException unreadable) {
                throw new UncheckedIOException(unreadable);
            }
        }
        return migrations;
    }

    /**
     * The prefix of the targets under a migration line whose own target is
     * {@code line}: the empty string for a line that is the module directory
     * itself ({@code module:.}), else the line ended by a slash.
     */
    private static String prefix(String line) {
        return line.isEmpty() ? "" : line + "/";
    }

    /** The target of a file: its path relative to the module directory, with forward slashes. */
    private static String target(Path module, Path file) {
        return module.toAbsolutePath().normalize().relativize(file.toAbsolutePath().normalize()).toString()
            .replace(File.separatorChar, '/');
    }
}
