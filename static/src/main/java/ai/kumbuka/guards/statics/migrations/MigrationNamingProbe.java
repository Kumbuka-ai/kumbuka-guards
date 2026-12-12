/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.migrations;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.GuardedClasses;
import ai.kumbuka.guards.statics.Migrations;
import ai.kumbuka.guards.statics.ProbeSettings;
import ai.kumbuka.guards.statics.ServiceClasses;
import ai.kumbuka.guards.statics.SourceTree;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Migrations are named {@code V<n>__<snake_case>.sql}, run with the tenancy
 * callback before each, and name their indexes and constraints after the table
 * they belong to (C18.1, C18.3).
 *
 * <h2>The file form</h2>
 *
 * Every file of every migration line is {@code V<n>__<snake_case>.sql}, or
 * {@code V<n>_<m>__<snake_case>.sql} for a step between two versions already
 * released, which Flyway applies as version {@code n.m}; no number starts with
 * 0. Anything else Flyway skips or misorders.
 *
 * <h2>The callback</h2>
 *
 * {@code tenancy.TenantMigrationCallback} exists under the base package, reads
 * {@code Event.BEFORE_EACH_MIGRATE}, and is registered in
 * {@code quarkus.flyway.callbacks} of the main configuration (or the
 * {@code callbacks} key of a named datasource), which is the only way Flyway
 * calls it.
 *
 * <h2>The names</h2>
 *
 * The migrations of each line are replayed in the order Flyway applies them,
 * following every name they give, rename and drop, and the names that stand at
 * the end are judged: {@code idx_<table>_...} for an index, {@code uq_<table>_...}
 * for a unique constraint or unique index, {@code ck_<table>_...} for a check,
 * {@code fk_<table>_<target>...} for a foreign key. A primary key and an
 * exclusion constraint are none of the four and are not judged. A name an
 * applied migration gave against the rule cannot be changed in that migration;
 * a later migration renames it, and the probe judges the new name. A name that
 * stands against the rule on purpose is a declared departure, by the name.
 *
 * <h2>Settings</h2>
 *
 * <ul>
 *   <li>{@code schema}: the schema the migrations write; default
 *       {@code quarkus.flyway.default-schema}, else the service name.</li>
 * </ul>
 *
 * <p>The migration lines are {@code settings.SourceTree.migrationLines}.
 */
@ExtendWith(GuardProfileExtension.class)
public final class MigrationNamingProbe {

    /** The file form of C18.1, with a step between two versions. */
    public static final Pattern FILE = Pattern.compile("V[1-9]\\d*(?:_[1-9]\\d*)?__[a-z0-9]+(?:_[a-z0-9]+)*\\.sql");

    private static final String EVENT = "org.flywaydb.core.api.callback.Event";

    @Test
    void every_migration_has_the_contract_s_names(GuardProfile profile) {
        ProbeSettings settings = ProbeSettings.of(profile, MigrationNamingProbe.class.getSimpleName(), "schema");
        SourceTree tree = SourceTree.of(profile);
        Properties configuration = tree.configuration();
        String schema = settings.string("schema", configuration.getProperty("quarkus.flyway.default-schema",
            profile.service()));
        Findings findings = Findings.of(profile, MigrationNamingProbe.class, "C18.1, C18.3");

        for (List<Migrations.Migration> line : Migrations.lines(tree)) {
            Map<String, String> texts = new LinkedHashMap<>();
            for (Migrations.Migration migration : line) {
                if (!FILE.matcher(migration.file()).matches()) {
                    findings.add(migration.file(), "is not V<n>__<snake_case>.sql nor V<n>_<m>__<snake_case>.sql "
                        + "(in " + migration.line() + ")");
                }
                texts.put(migration.file(), migration.text());
            }
            standingNames(schema, texts).forEach(findings::add);
        }

        String callback = profile.basePackage() + ".tenancy.TenantMigrationCallback";
        boolean readsTheEvent = GuardedClasses.of(profile).stream()
            .filter(type -> ServiceClasses.topLevelOf(type.getName()).equals(callback))
            .flatMap(type -> type.getFieldAccessesFromSelf().stream())
            .anyMatch(access -> access.getTargetOwner().getName().equals(EVENT)
                && access.getName().equals("BEFORE_EACH_MIGRATE"));
        if (!readsTheEvent) {
            findings.add(callback, "is absent or reads no Event.BEFORE_EACH_MIGRATE; the tenant is bound before each "
                + "migration");
        }
        boolean registered = configuration.stringPropertyNames().stream()
            .filter(key -> key.replaceFirst("^%[^.]+\\.", "").matches("quarkus\\.flyway\\.(?:[^.]+\\.)?callbacks"))
            .map(configuration::getProperty)
            .anyMatch(value -> Arrays.stream(value.split(",")).map(String::strip).anyMatch(callback::equals));
        if (!registered) {
            findings.add(callback + " registration", "is not named in quarkus.flyway.callbacks of "
                + tree.configurationFile());
        }

        findings.assertNone("every migration has the versioned form, runs with the tenancy callback before each, "
                + "and names its indexes and constraints after their table",
            "Name a migration V<n>__<snake_case>.sql; register tenancy.TenantMigrationCallback on "
                + "BEFORE_EACH_MIGRATE; name an index or constraint idx_, uq_, ck_ or fk_, then its table, then "
                + "what it holds, renaming one an applied migration gave in a new migration.");
    }

    /** One name the migrations give, with what it names. */
    private record Named(String table, String kind, String target, String version, Set<String> columns) {

        Named renamedIn(String later) {
            return new Named(table, kind, target, later, columns);
        }
    }

    /** Every name that stands at the end of the replay against the rule, with why. */
    static Map<String, String> standingNames(String schema, Map<String, String> migrations) {
        String table = "(?:\"?" + Pattern.quote(schema) + "\"?\\.)?\"?(\\w+)\"?";
        Pattern createTable = Pattern.compile("CREATE\\s+(?:UNLOGGED\\s+)?TABLE\\s+(?:IF\\s+NOT\\s+EXISTS\\s+)?"
            + table + "\\s*\\(", Pattern.CASE_INSENSITIVE);
        Pattern alterTable = Pattern.compile("ALTER\\s+TABLE\\s+(?:IF\\s+EXISTS\\s+)?(?:ONLY\\s+)?" + table,
            Pattern.CASE_INSENSITIVE);
        Pattern constraint = Pattern.compile("\\bCONSTRAINT\\s+\"?(\\w+)\"?\\s+(UNIQUE|CHECK|PRIMARY\\s+KEY|EXCLUDE"
            + "|NOT\\s+NULL|NULL|DEFAULT|FOREIGN\\s+KEY\\s*\\([^)]*\\)\\s*REFERENCES\\s+" + table
            + "|REFERENCES\\s+" + table + ")", Pattern.CASE_INSENSITIVE);
        Pattern renameConstraint = Pattern.compile("\\bRENAME\\s+CONSTRAINT\\s+\"?(\\w+)\"?\\s+TO\\s+\"?(\\w+)\"?",
            Pattern.CASE_INSENSITIVE);
        Pattern dropColumn = Pattern.compile("\\bDROP\\s+(?:COLUMN\\s+)?(?:IF\\s+EXISTS\\s+)?\"?(\\w+)\"?",
            Pattern.CASE_INSENSITIVE);
        Pattern dropConstraint = Pattern.compile("\\bDROP\\s+CONSTRAINT\\s+(?:IF\\s+EXISTS\\s+)?\"?(\\w+)\"?",
            Pattern.CASE_INSENSITIVE);
        Pattern renameTable = Pattern.compile("^\\s*RENAME\\s+TO\\s+\"?(\\w+)\"?", Pattern.CASE_INSENSITIVE);
        Pattern createIndex = Pattern.compile("CREATE\\s+(UNIQUE\\s+)?INDEX\\s+(?:CONCURRENTLY\\s+)?(?:IF\\s+NOT\\s+"
            + "EXISTS\\s+)?\"?(\\w+)\"?\\s+ON\\s+(?:ONLY\\s+)?" + table, Pattern.CASE_INSENSITIVE);
        Pattern alterIndex = Pattern.compile("ALTER\\s+INDEX\\s+(?:IF\\s+EXISTS\\s+)?" + table + "\\s+RENAME\\s+TO\\s+"
            + "\"?(\\w+)\"?", Pattern.CASE_INSENSITIVE);
        Pattern dropIndex = Pattern.compile("DROP\\s+INDEX\\s+(?:CONCURRENTLY\\s+)?(?:IF\\s+EXISTS\\s+)?(.+)",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
        Pattern dropTable = Pattern.compile("DROP\\s+TABLE\\s+(?:IF\\s+EXISTS\\s+)?(.+)",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

        Map<String, Named> names = new LinkedHashMap<>();
        for (Map.Entry<String, String> migration : migrations.entrySet()) {
            String version = migration.getKey().replaceFirst("__.*", "");
            for (String statement : Migrations.statements(migration.getValue())) {
                Matcher m;
                if ((m = createTable.matcher(statement)).lookingAt()) {
                    constraints(constraint, m.group(1).toLowerCase(Locale.ROOT), statement.substring(m.end()), version,
                        names);
                } else if ((m = alterTable.matcher(statement)).lookingAt()) {
                    String owner = m.group(1).toLowerCase(Locale.ROOT);
                    String actions = statement.substring(m.end());
                    Matcher renamed = renameTable.matcher(actions);
                    if (renamed.find()) {
                        String to = renamed.group(1).toLowerCase(Locale.ROOT);
                        names.replaceAll((name, named) -> named.table().equals(owner)
                            ? new Named(to, named.kind(), named.target(), named.version(), named.columns()) : named);
                        continue;
                    }
                    Matcher rename = renameConstraint.matcher(actions);
                    while (rename.find()) {
                        Named was = names.remove(rename.group(1).toLowerCase(Locale.ROOT));
                        names.put(rename.group(2).toLowerCase(Locale.ROOT), was == null
                            ? new Named(owner, "constraint", null, version, Set.of())
                            : was.renamedIn(version));
                    }
                    Matcher drop = dropConstraint.matcher(actions);
                    while (drop.find()) {
                        names.remove(drop.group(1).toLowerCase(Locale.ROOT));
                    }
                    Matcher dropped = dropColumn.matcher(actions);
                    while (dropped.find()) {
                        String column = dropped.group(1).toLowerCase(Locale.ROOT);
                        if (!column.equals("constraint") && !column.equals("default") && !column.equals("not")) {
                            // A dropped column takes every index and constraint of its table that involves it.
                            names.values().removeIf(named -> named.table().equals(owner)
                                && named.columns().contains(column));
                        }
                    }
                    constraints(constraint, owner, actions, version, names);
                } else if ((m = createIndex.matcher(statement)).lookingAt()) {
                    names.put(m.group(2).toLowerCase(Locale.ROOT), new Named(m.group(3).toLowerCase(Locale.ROOT),
                        m.group(1) != null ? "unique index" : "index", null, version,
                        columnsIn(statement, m.end())));
                } else if ((m = alterIndex.matcher(statement)).lookingAt()) {
                    Named was = names.remove(m.group(1).toLowerCase(Locale.ROOT));
                    if (was != null) {
                        names.put(m.group(2).toLowerCase(Locale.ROOT), was.renamedIn(version));
                    }
                } else if ((m = dropIndex.matcher(statement)).lookingAt()) {
                    for (String dropped : objects(m.group(1))) {
                        names.remove(dropped);
                    }
                } else if ((m = dropTable.matcher(statement)).lookingAt()) {
                    for (String dropped : objects(m.group(1))) {
                        names.values().removeIf(named -> named.table().equals(dropped));
                    }
                }
            }
        }
        Map<String, String> offences = new LinkedHashMap<>();
        names.forEach((name, named) -> {
            String why = offence(name, named);
            if (why != null) {
                offences.put(name, why + " (" + named.version() + ")");
            }
        });
        return offences;
    }

    private static void constraints(Pattern constraint, String owner, String text, String version,
                                    Map<String, Named> names) {
        Matcher c = constraint.matcher(text);
        while (c.find()) {
            String kind = c.group(2).toUpperCase(Locale.ROOT).replaceAll("\\s+", " ");
            String target = c.group(3) != null ? c.group(3) : c.group(4);
            String normalised = kind.startsWith("FOREIGN KEY") || kind.startsWith("REFERENCES") ? "foreign key"
                : kind.startsWith("PRIMARY KEY") ? "primary key"
                : kind.toLowerCase(Locale.ROOT);
            int definition = kind.startsWith("FOREIGN KEY") ? text.indexOf('(', c.start(2)) : c.end(2);
            names.put(c.group(1).toLowerCase(Locale.ROOT), new Named(owner, normalised,
                target == null ? null : target.toLowerCase(Locale.ROOT), version, columnsIn(text, definition)));
        }
    }

    /** The identifiers in the first parenthesised group at or after {@code from}: the columns a name involves. */
    private static Set<String> columnsIn(String text, int from) {
        int open = text.indexOf('(', from);
        if (open < 0 || !text.substring(from, open).isBlank()) {
            return Set.of();
        }
        int depth = 0;
        for (int i = open; i < text.length(); i++) {
            if (text.charAt(i) == '(') {
                depth++;
            } else if (text.charAt(i) == ')' && --depth == 0) {
                Set<String> words = new TreeSet<>();
                Matcher word = Pattern.compile("\\b[a-z_][a-z0-9_]*\\b").matcher(
                    text.substring(open + 1, i).toLowerCase(Locale.ROOT).replaceAll("'[^']*'", ""));
                while (word.find()) {
                    words.add(word.group());
                }
                return words;
            }
        }
        return Set.of();
    }

    /** Why a standing name breaks the rule, or null where it keeps it or names nothing the rule judges. */
    private static String offence(String name, Named named) {
        String t = named.table();
        return switch (named.kind()) {
            case "unique" -> name.startsWith("uq_" + t + "_") ? null
                : "a unique constraint of " + t + " is named uq_" + t + "_...";
            case "check" -> name.startsWith("ck_" + t + "_") ? null : "a check of " + t + " is named ck_" + t + "_...";
            case "foreign key" -> name.startsWith("fk_" + t + "_" + named.target()) ? null
                : "a foreign key of " + t + " to " + named.target() + " is named fk_" + t + "_" + named.target() + "...";
            case "index" -> name.startsWith("idx_" + t + "_") ? null : "an index of " + t + " is named idx_" + t + "_...";
            case "unique index" -> name.startsWith("idx_" + t + "_") || name.startsWith("uq_" + t + "_") ? null
                : "a unique index of " + t + " is named uq_" + t + "_... or idx_" + t + "_...";
            case "constraint" -> List.of("idx_", "uq_", "ck_", "fk_").stream().anyMatch(p -> name.startsWith(p + t + "_"))
                ? null : "a constraint of " + t + " is named idx_, uq_, ck_ or fk_ " + t + "_...";
            default -> null;
        };
    }

    /** The object names of a DROP statement, schema and options removed. */
    private static List<String> objects(String list) {
        return Arrays.stream(list.replaceAll("(?i)\\b(CASCADE|RESTRICT)\\b", "").split(","))
            .map(String::strip)
            .filter(s -> !s.isEmpty())
            .map(s -> s.replace("\"", ""))
            .map(s -> s.substring(s.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT))
            .toList();
    }
}
