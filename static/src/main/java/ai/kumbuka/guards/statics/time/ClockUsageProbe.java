/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.time;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.core.ProfileKind;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.GuardedClasses;
import ai.kumbuka.guards.statics.Migrations;
import ai.kumbuka.guards.statics.ProbeSettings;
import ai.kumbuka.guards.statics.ServiceClasses;
import ai.kumbuka.guards.statics.SourceTree;
import com.tngtech.archunit.core.domain.AccessTarget;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaCodeUnitAccess;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The current time comes from one injected {@code java.time.Clock}, and no
 * database trigger or default sets a time the application reads back as a
 * token (C20.1, with C10.1).
 *
 * <h2>The Java half, read from the compiled classes</h2>
 *
 * In the production classes under the base package, each of these is a
 * finding: a {@code now} of a {@code java.time} type without a {@code Clock}
 * argument, {@code System.currentTimeMillis()}, {@code new java.util.Date()},
 * {@code Calendar.getInstance}, and a system clock ({@code Clock.systemUTC},
 * {@code systemDefaultZone}, {@code system}) built anywhere but in the one
 * producer that hands the service its clock. Calls and method references count
 * alike, so a static import or {@code Instant::now} is seen as well as
 * {@code Instant.now()}. {@code Instant.now(clock)} is the admitted form.
 *
 * <h2>The database half, read from the migrations</h2>
 *
 * The migrations of every line are replayed in the order Flyway applies them,
 * and what they leave on each token column is read: a column default that is a
 * time function of the database, and a trigger on the column's table whose
 * function assigns the column such a time. A default or a trigger dropped later
 * is gone, one created again is back, and a renamed column keeps what it had.
 *
 * <h2>The closed module of an edition</h2>
 *
 * The Java half runs against every profile. The database half runs against a
 * service and the router always. Against the closed module of an edition (the
 * profile {@code edition}) it runs where the module carries a migration line
 * ({@link SourceTree#carriesMigrationLines()}), and then {@code tokenColumns} is
 * required as for a service. A closed module without a migration line owns no
 * table and hands out no token of its own: the half has no subject there, so it
 * yields no finding and asks for no setting. The condition is read off the
 * module's tree; no setting turns it.
 *
 * <h2>Settings</h2>
 *
 * <ul>
 *   <li>{@code tokenColumns} (required, except for a closed module of an edition
 *       without a migration line): the columns the service reads back as
 *       a conflict token, as {@code table.column}, comma-separated.</li>
 *   <li>{@code producer}: the class that builds the system clock, relative to
 *       the base package; default {@code domain.ServiceClock}.</li>
 *   <li>{@code schema}: the schema the migrations write; default
 *       {@code quarkus.flyway.default-schema}, else the service name.</li>
 * </ul>
 *
 * <p>Departures are declared per class (its fully qualified name) or per token
 * finding ({@code table.column default}, {@code table.column trigger <name>}).
 * A default kept for the image before the clock moved into the application is
 * such a departure, with that reason.
 */
@ExtendWith(GuardProfileExtension.class)
public final class ClockUsageProbe {

    private static final Set<String> TIME_TYPES = Set.of("java.time.Instant", "java.time.LocalDateTime",
        "java.time.LocalDate", "java.time.LocalTime", "java.time.OffsetDateTime", "java.time.OffsetTime",
        "java.time.ZonedDateTime", "java.time.Year", "java.time.YearMonth", "java.time.MonthDay");

    private static final String TIME_FUNCTION = "(?:now\\s*\\(\\s*\\)|current_timestamp|current_time|current_date|"
        + "clock_timestamp\\s*\\(\\s*\\)|statement_timestamp\\s*\\(\\s*\\)|transaction_timestamp\\s*\\(\\s*\\)|"
        + "localtimestamp|localtime)";
    private static final Pattern TIME_VALUE = Pattern.compile("^\\s*\\(?\\s*" + TIME_FUNCTION, Pattern.CASE_INSENSITIVE);
    private static final Pattern TIME_DEFAULT = Pattern.compile("\\bDEFAULT\\s+\\(?\\s*" + TIME_FUNCTION,
        Pattern.CASE_INSENSITIVE);

    @Test
    void the_time_comes_from_the_injected_clock(GuardProfile profile) {
        ProbeSettings settings = ProbeSettings.of(profile, ClockUsageProbe.class.getSimpleName(),
            "tokenColumns", "producer", "schema");
        Findings findings = Findings.of(profile, ClockUsageProbe.class, "C20.1");
        String producer = profile.basePackage() + "." + settings.string("producer", "domain.ServiceClock");

        for (JavaClass type : GuardedClasses.of(profile)) {
            String owner = ServiceClasses.topLevelOf(type.getName());
            List<JavaAccess<?>> accesses = new ArrayList<>(type.getMethodCallsFromSelf());
            accesses.addAll(type.getMethodReferencesFromSelf());
            accesses.addAll(type.getConstructorCallsFromSelf());
            for (JavaAccess<?> access : accesses) {
                String read = timeRead(access, owner.equals(producer));
                if (read != null) {
                    findings.add(owner, "reads the time past the clock: " + read + " (line "
                        + access.getLineNumber() + ")");
                }
            }
        }

        SourceTree tree = SourceTree.of(profile);
        if (profile.profile() != ProfileKind.EDITION || tree.carriesMigrationLines()) {
            List<String> tokenColumns = settings.list("tokenColumns", List.of());
            if (tokenColumns.isEmpty()) {
                settings.required("tokenColumns", "the probe reads which columns the service hands out as a "
                    + "conflict token, as table.column, and judges what the migrations leave on them");
            }
            String schema = settings.string("schema",
                tree.configuration().getProperty("quarkus.flyway.default-schema", profile.service()));
            for (List<Migrations.Migration> line : Migrations.lines(tree)) {
                Map<String, String> migrations = new LinkedHashMap<>();
                line.forEach(m -> migrations.put(m.file(), m.text()));
                replay(schema, tokenColumns, migrations).forEach(findings::add);
            }
        }

        findings.assertNone("the current time is read from one injected java.time.Clock, and no trigger or "
                + "default of the database writes a time the service hands out as a token",
            "Inject java.time.Clock and read it, Instant.now(clock); build the system clock only in "
                + producer + "; drop a trigger or default that stamps a token column in a new migration, and "
                + "let the service write the token from its clock (C10.1).");
    }

    /** What an access reads past the clock, written for the message, or null where it reads nothing. */
    static String timeRead(JavaAccess<?> access, boolean inProducer) {
        AccessTarget target = access.getTarget();
        String owner = target.getOwner().getName();
        String name = target.getName();
        List<String> parameters = access instanceof JavaCodeUnitAccess<?> call
            ? call.getTarget().getRawParameterTypes().stream().map(JavaClass::getName).toList()
            : List.of();
        String simple = owner.substring(owner.lastIndexOf('.') + 1);
        if (TIME_TYPES.contains(owner) && name.equals("now") && !parameters.contains("java.time.Clock")) {
            return simple + ".now(" + String.join(", ", parameters) + ")";
        }
        if (owner.equals("java.lang.System") && name.equals("currentTimeMillis")) {
            return "System.currentTimeMillis()";
        }
        if (owner.equals("java.util.Date") && name.equals("<init>") && parameters.isEmpty()) {
            return "new Date()";
        }
        if (owner.equals("java.util.Calendar") && name.equals("getInstance")) {
            return "Calendar.getInstance(" + String.join(", ", parameters) + ")";
        }
        if (owner.equals("java.time.Clock") && Set.of("systemUTC", "systemDefaultZone", "system").contains(name)
                && !inProducer) {
            return "Clock." + name + "(), outside the producer";
        }
        return null;
    }

    /**
     * Replays the migrations of one line, by file name and text in the order
     * given, and answers each token column a default or a trigger leaves
     * setting a time: the target and what sets it, with the version.
     */
    static Map<String, String> replay(String schema, List<String> tokenColumns, Map<String, String> migrations) {
        String table = "(?:\"?" + Pattern.quote(schema) + "\"?\\.)?\"?(\\w+)\"?";
        Pattern createTable = Pattern.compile("CREATE\\s+(?:UNLOGGED\\s+)?TABLE\\s+(?:IF\\s+NOT\\s+EXISTS\\s+)?"
            + table + "\\s*\\(", Pattern.CASE_INSENSITIVE);
        Pattern alterTable = Pattern.compile("ALTER\\s+TABLE\\s+(?:IF\\s+EXISTS\\s+)?(?:ONLY\\s+)?" + table,
            Pattern.CASE_INSENSITIVE);
        Pattern alterDefault = Pattern.compile("\\bALTER\\s+(?:COLUMN\\s+)?\"?(\\w+)\"?\\s+(?:SET\\s+DEFAULT\\s+"
            + "([^,]+)|DROP\\s+DEFAULT)", Pattern.CASE_INSENSITIVE);
        Pattern addColumn = Pattern.compile("\\bADD\\s+(?:COLUMN\\s+)?(?:IF\\s+NOT\\s+EXISTS\\s+)?\"?(\\w+)\"?\\s+"
            + "([^,]+)", Pattern.CASE_INSENSITIVE);
        Pattern dropColumn = Pattern.compile("\\bDROP\\s+(?:COLUMN\\s+)?(?:IF\\s+EXISTS\\s+)?\"?(\\w+)\"?",
            Pattern.CASE_INSENSITIVE);
        Pattern renameColumn = Pattern.compile("\\bRENAME\\s+(?:COLUMN\\s+)?\"?(\\w+)\"?\\s+TO\\s+\"?(\\w+)\"?",
            Pattern.CASE_INSENSITIVE);
        Pattern createFunction = Pattern.compile("CREATE\\s+(?:OR\\s+REPLACE\\s+)?FUNCTION\\s+" + table,
            Pattern.CASE_INSENSITIVE);
        Pattern assigned = Pattern.compile("NEW\\.\"?(\\w+)\"?\\s*:?=\\s*" + TIME_FUNCTION, Pattern.CASE_INSENSITIVE);
        Pattern createTrigger = Pattern.compile("CREATE\\s+(?:OR\\s+REPLACE\\s+)?(?:CONSTRAINT\\s+)?TRIGGER\\s+"
            + "\"?(\\w+)\"?", Pattern.CASE_INSENSITIVE);
        Pattern triggerOn = Pattern.compile("\\bON\\s+" + table, Pattern.CASE_INSENSITIVE);
        Pattern triggerExecutes = Pattern.compile("\\bEXECUTE\\s+(?:FUNCTION|PROCEDURE)\\s+" + table,
            Pattern.CASE_INSENSITIVE);
        Pattern dropTrigger = Pattern.compile("DROP\\s+TRIGGER\\s+(?:IF\\s+EXISTS\\s+)?\"?(\\w+)\"?\\s+ON\\s+" + table,
            Pattern.CASE_INSENSITIVE);
        Pattern dropTable = Pattern.compile("DROP\\s+TABLE\\s+(?:IF\\s+EXISTS\\s+)?" + table, Pattern.CASE_INSENSITIVE);

        Map<String, String> defaults = new LinkedHashMap<>();
        Map<String, Set<String>> stampedBy = new LinkedHashMap<>();
        Map<String, String[]> triggers = new LinkedHashMap<>();
        for (Map.Entry<String, String> migration : migrations.entrySet()) {
            String version = migration.getKey().replaceFirst("__.*", "");
            for (String statement : Migrations.statements(migration.getValue())) {
                Matcher m;
                if ((m = createTable.matcher(statement)).lookingAt()) {
                    String name = m.group(1).toLowerCase();
                    for (String element : elements(statement.substring(m.end()))) {
                        String[] words = element.strip().split("\\s+", 2);
                        if (words.length > 1 && TIME_DEFAULT.matcher(words[1]).find()) {
                            defaults.put(name + "." + words[0].replace("\"", "").toLowerCase(), version);
                        }
                    }
                } else if ((m = alterTable.matcher(statement)).lookingAt()) {
                    String name = m.group(1).toLowerCase();
                    String actions = statement.substring(m.end());
                    Matcher renamed = renameColumn.matcher(actions);
                    if (renamed.find()) {
                        String from = defaults.remove(name + "." + renamed.group(1).toLowerCase());
                        if (from != null) {
                            defaults.put(name + "." + renamed.group(2).toLowerCase(), from);
                        }
                        continue;
                    }
                    for (String action : elements(actions + ")")) {
                        Matcher column;
                        if ((column = alterDefault.matcher(action)).find()) {
                            String key = name + "." + column.group(1).toLowerCase();
                            if (column.group(2) != null && TIME_VALUE.matcher(column.group(2)).find()) {
                                defaults.put(key, version);
                            } else {
                                defaults.remove(key);
                            }
                        } else if ((column = addColumn.matcher(action)).find()
                                && !column.group(1).equalsIgnoreCase("CONSTRAINT")) {
                            if (TIME_DEFAULT.matcher(column.group(2)).find()) {
                                defaults.put(name + "." + column.group(1).toLowerCase(), version);
                            }
                        } else if ((column = dropColumn.matcher(action)).find()
                                && !column.group(1).equalsIgnoreCase("CONSTRAINT")
                                && !column.group(1).equalsIgnoreCase("DEFAULT")) {
                            defaults.remove(name + "." + column.group(1).toLowerCase());
                        }
                    }
                } else if ((m = createFunction.matcher(statement)).lookingAt()) {
                    Set<String> columns = new LinkedHashSet<>();
                    Matcher stamp = assigned.matcher(statement);
                    while (stamp.find()) {
                        columns.add(stamp.group(1).toLowerCase());
                    }
                    stampedBy.put(m.group(1).toLowerCase(), columns);
                } else if ((m = createTrigger.matcher(statement)).lookingAt()) {
                    Matcher on = triggerOn.matcher(statement);
                    Matcher executes = triggerExecutes.matcher(statement);
                    if (on.find() && executes.find()) {
                        triggers.put(on.group(1).toLowerCase() + "/" + m.group(1).toLowerCase(),
                            new String[] {executes.group(1).toLowerCase(), version});
                    }
                } else if ((m = dropTrigger.matcher(statement)).lookingAt()) {
                    triggers.remove(m.group(2).toLowerCase() + "/" + m.group(1).toLowerCase());
                } else if ((m = dropTable.matcher(statement)).lookingAt()) {
                    String name = m.group(1).toLowerCase();
                    defaults.keySet().removeIf(key -> key.startsWith(name + "."));
                    triggers.keySet().removeIf(key -> key.startsWith(name + "/"));
                }
            }
        }
        Map<String, String> found = new LinkedHashMap<>();
        for (String column : tokenColumns) {
            String key = column.toLowerCase();
            if (defaults.containsKey(key)) {
                found.put(column + " default", "a column default sets the token to a time of the database ("
                    + defaults.get(key) + ")");
            }
            String tableName = key.substring(0, key.indexOf('.'));
            String columnName = key.substring(key.indexOf('.') + 1);
            triggers.forEach((trigger, fired) -> {
                if (trigger.startsWith(tableName + "/") && stampedBy.getOrDefault(fired[0], Set.of()).contains(columnName)) {
                    String name = trigger.substring(tableName.length() + 1);
                    found.put(column + " trigger " + name, "the trigger " + name
                        + " sets the token to a time of the database (" + fired[1] + ")");
                }
            });
        }
        return found;
    }

    /** The elements of a parenthesised list, split at the commas outside nested parentheses. */
    static List<String> elements(String afterOpening) {
        List<String> elements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int depth = 1;
        for (int i = 0; i < afterOpening.length() && depth > 0; i++) {
            char c = afterOpening.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
                if (depth == 0) {
                    break;
                }
            } else if (c == ',' && depth == 1) {
                elements.add(current.toString());
                current.setLength(0);
                continue;
            }
            current.append(c);
        }
        if (!current.toString().isBlank()) {
            elements.add(current.toString());
        }
        return elements;
    }
}
