/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.edition;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.core.ProfileKind;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.ProbeSettings;
import ai.kumbuka.guards.statics.SourceTree;
import ai.kumbuka.guards.statics.texts.MessageBundleProbe;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The community code of a service carries no logic of the enterprise part of
 * the control field catalogue (DEC-0060/C1, C11; ADR-0018/C12).
 * <strong>Conditional:</strong> it runs against the community repository of a
 * service, profile {@code service}.
 *
 * <p>The catalogue of DEC-0060/C1 holds {@code record} and
 * {@code versioned_ref} in its enterprise part; an enterprise build carries
 * them by replacing the type check (C11), and the community code must not
 * name them. An enterprise edition repository, profile {@code edition},
 * carries that part by design, and the router no catalogue: against either the
 * probe does not run and the report says so, aborted with the reason and
 * reported as skipped, never as passed.
 *
 * <p>Three places are searched, each where a type would have to be named to
 * be carried: the main sources, comments removed -- no string literal names
 * either type, and nothing names {@code versioned_ref} at all; the migration
 * lines ({@code settings.SourceTree.migrationLines}) -- no SQL literal names
 * either type; and the texts of the message bundles, entry by entry -- none
 * names {@code versioned_ref}, and {@code record}, a word of its own in any
 * case, is a type where the text says what a caller may send
 * ({@code argument.properties}, {@code value.properties}) or where an entry
 * lists the types, which it does where it names {@code secret_ref}, the one
 * community type no text names in another sense. Elsewhere "record" is prose,
 * and so is the idiom "on record" wherever it stands ("stays on record"); the
 * plural is a verb. The names are DEC-0060's, held here.
 *
 * <p>The probe reads the bundle directory of {@code settings.MessageBundleProbe.messages}.
 * DEC-0060/C11 holds for every community build, so this probe admits no
 * declared departure.
 */
@ExtendWith(GuardProfileExtension.class)
public final class EnterpriseCatalogueAbsenceProbe {

    /** The enterprise part of the catalogue (DEC-0060/C1). */
    public static final List<String> ENTERPRISE_TYPES = List.of("record", "versioned_ref");

    private static final Pattern JAVA_LITERAL = Pattern.compile("\"(record|versioned_ref)\"");
    private static final Pattern SQL_LITERAL = Pattern.compile("'(record|versioned_ref)'");
    private static final String VERSIONED_REF = "versioned_ref";
    private static final String SECRET_REF = "secret_ref";
    private static final Pattern RECORD = Pattern.compile("\\brecord\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern ON_RECORD = Pattern.compile("\\bon\\s+record\\b", Pattern.CASE_INSENSITIVE);
    private static final Set<String> ARGUMENT_TEXTS = Set.of("argument.properties", "value.properties");

    @Test
    void the_community_code_names_no_enterprise_type_of_the_catalogue(GuardProfile profile) {
        Assumptions.assumeTrue(profile.profile() == ProfileKind.SERVICE, () -> "not run against "
            + profile.service() + ": the profile is " + profile.profile().yamlName() + ", and DEC-0060/C11 binds the "
            + "community repository of a service, profile service");
        SourceTree tree = SourceTree.of(profile);
        String directory = ProbeSettings.of(profile, MessageBundleProbe.class.getSimpleName(), "messages")
            .string("messages", "messages");
        List<Path> sources = tree.mainSources();
        List<Path> migrations = new ArrayList<>();
        tree.migrationLines().forEach(line -> migrations.addAll(files(line, ".sql")));
        Path messages = tree.mainResources().resolve(directory);
        List<Path> texts = Files.isDirectory(messages) ? files(messages, ".properties") : List.of();
        if (sources.isEmpty() || migrations.isEmpty() || texts.isEmpty()) {
            throw new AssertionError(EnterpriseCatalogueAbsenceProbe.class.getSimpleName() + " against "
                + profile.service() + ": read " + sources.size() + " source(s), " + migrations.size()
                + " migration(s) and " + texts.size() + " text file(s) under " + messages + "; a search that finds "
                + "nowhere to look passes for want of looking");
        }
        Findings findings = Findings.of(profile, EnterpriseCatalogueAbsenceProbe.class, "DEC-0060/C11");
        for (Path file : sources) {
            javaOffences(file.getFileName().toString(), SourceTree.code(file)).forEach(o -> add(findings, o));
        }
        for (Path file : migrations) {
            named(file.getFileName().toString(), SQL_LITERAL.matcher(SourceTree.text(file))).forEach(o -> add(findings, o));
        }
        for (Path file : texts) {
            textOffences(file.getFileName().toString(), SourceTree.text(file)).forEach(o -> add(findings, o));
        }
        findings.assertNoneAdmittingNoDeparture("the community code, its migrations and its texts name neither "
                + ENTERPRISE_TYPES + " as a type",
            "Take the logic of the enterprise types out of the community code; an enterprise build carries them by "
                + "replacing the type check (DEC-0060/C11).");
    }

    private static void add(Findings findings, String offence) {
        int names = offence.indexOf(" names ");
        findings.add(offence.substring(0, names), offence.substring(names + 1));
    }

    /** The enterprise types a Java source names, its comments removed. */
    static List<String> javaOffences(String name, String code) {
        List<String> offences = named(name, JAVA_LITERAL.matcher(code));
        if (offences.isEmpty() && code.contains(VERSIONED_REF)) {
            offences.add(name + " names the type " + VERSIONED_REF);
        }
        return offences;
    }

    /** The enterprise types the entries of a text name, by key in their order. */
    static List<String> textOffences(String name, String text) {
        Properties entries = new Properties();
        try {
            entries.load(new StringReader(text));
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
        List<String> offences = new ArrayList<>();
        for (String key : new TreeSet<>(entries.stringPropertyNames())) {
            String entry = entries.getProperty(key);
            if (entry.contains(VERSIONED_REF)) {
                offences.add(name + " names the type " + VERSIONED_REF + " in " + key);
            }
            boolean listsTypes = ARGUMENT_TEXTS.contains(name) || entry.contains(SECRET_REF);
            if (listsTypes && RECORD.matcher(ON_RECORD.matcher(entry).replaceAll(" ")).find()) {
                offences.add(name + " names the type record in " + key);
            }
        }
        return offences;
    }

    private static List<String> named(String name, Matcher literals) {
        List<String> offences = new ArrayList<>();
        while (literals.find()) {
            offences.add(name + " names the type " + literals.group(1));
        }
        return offences;
    }

    private static List<Path> files(Path directory, String suffix) {
        try (Stream<Path> found = Files.walk(directory)) {
            return found.filter(file -> file.toString().endsWith(suffix) && Files.isRegularFile(file)).sorted().toList();
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
    }
}
