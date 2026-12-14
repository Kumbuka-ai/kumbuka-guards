/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.texts;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.core.ProfileKind;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.GuardedClasses;
import ai.kumbuka.guards.statics.JavaText;
import ai.kumbuka.guards.statics.ProbeSettings;
import ai.kumbuka.guards.statics.SourceTree;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Every text addressed to a caller lives in a Qute type-safe message bundle,
 * one bundle per kind of text, one set of texts per service (C12.1, C12.2,
 * C12.4).
 *
 * <h2>What it holds</h2>
 *
 * <ul>
 *   <li>Every method of a bundle carries {@code @Message} without a value, so a
 *       text lives in the bundle's file under {@code messages/} and the build
 *       fails where the file lacks one; the file's keys are exactly the
 *       bundle's methods, since a text nothing renders is a text nobody checks
 *       (C12.1).</li>
 *   <li>Each bundle is one of the kinds C12.2 names, under its name and file:
 *       {@code RefusalMessages} ({@code refusal}), {@code RefusalRemedies}
 *       ({@code remedy}), {@code ToolDescriptions} ({@code tool}),
 *       {@code NextStepTexts} ({@code next}), {@code ArgumentDescriptions}
 *       ({@code argument}), {@code ValueDescriptions} ({@code value}),
 *       {@code Notices} ({@code notice}), {@code ProtocolMessages}
 *       ({@code protocol}), and {@code StoredTexts} ({@code stored}) in
 *       {@code domain}. A service declares only the kinds it uses.</li>
 *   <li>One set of texts: no {@code @Localized} bundle and no bundle file with
 *       a locale suffix (C12.4).</li>
 *   <li>No string literal of prose in the main sources stands anywhere but in
 *       a logger call, in the message of {@code Objects.requireNonNull},
 *       or in the message of a developer exception ({@code IllegalStateException}, {@code IllegalArgumentException},
 *       {@code UncheckedIOException}, {@code UnsupportedOperationException},
 *       {@code AssertionError}), which no surface answers with. A sentence in a
 *       refusal, an answer, a constant or a description is a text in Java code
 *       (C12.1). The packages that write SQL, {@code repository} and
 *       {@code tenancy}, are left out of this reading, and held instead to
 *       reach no caller: neither names the domain refusal
 *       {@code <Service>Exception}, the {@code SurfaceException}, an adapter
 *       package or a bundle.</li>
 * </ul>
 *
 * <h2>The closed module of an edition</h2>
 *
 * A service and the router address texts to callers, so each of them carries
 * at least one bundle, and a missing one is red. The closed module of an
 * edition (the profile {@code edition}) composes one community service and may
 * formulate no text of its own: its mappers answer with a bare status. There,
 * no bundle under the base package is no finding. Everything else holds there
 * as it holds for a service: no prose literal outside the admitted places, the
 * SQL packages reach no caller, no {@code @Localized} bundle and no locale
 * file, and a bundle the module does carry is held to every rule above.
 *
 * <p>Settings: {@code messages}, the directory of the bundle files under the
 * main resources; default {@code messages}. Departures are declared per class,
 * by its fully qualified name, or per bundle file name.
 */
@ExtendWith(GuardProfileExtension.class)
public final class MessageBundleProbe {

    /** The kinds of C12.2: bundle interface and the name of its file. */
    public static final Map<String, String> KINDS = Map.of(
        "RefusalMessages", "refusal", "RefusalRemedies", "remedy", "ToolDescriptions", "tool",
        "NextStepTexts", "next", "ArgumentDescriptions", "argument", "ValueDescriptions", "value",
        "Notices", "notice", "ProtocolMessages", "protocol", "StoredTexts", "stored");

    /** The calls whose literals are notes for the operator or a developer: the logger's, and requireNonNull's. */
    static final Set<String> LOGGER_METHODS = Set.of("trace", "tracef", "tracev", "debug", "debugf", "debugv",
        "info", "infof", "infov", "warn", "warnf", "warnv", "error", "errorf", "errorv", "requireNonNull");

    static final Set<String> DEVELOPER_NOTES = Set.of("IllegalStateException", "IllegalArgumentException",
        "UncheckedIOException", "UnsupportedOperationException", "AssertionError");

    static final Set<String> SQL_LAYERS = Set.of("repository", "tenancy");

    private static final Pattern LOCALE_SUFFIX = Pattern.compile("_[a-z]{2,3}([_-][A-Za-z]{2,4})*\\.properties$");

    @Test
    void every_text_for_a_caller_lives_in_a_bundle(GuardProfile profile) {
        ProbeSettings settings = ProbeSettings.of(profile, MessageBundleProbe.class.getSimpleName(), "messages");
        SourceTree tree = SourceTree.of(profile);
        Path messages = tree.mainResources().resolve(settings.string("messages", "messages"));
        Findings findings = Findings.of(profile, MessageBundleProbe.class, "C12.1, C12.2, C12.4");

        List<Class<?>> bundles = MessageBundles.of(profile);
        if (bundles.isEmpty() && profile.profile() != ProfileKind.EDITION) {
            throw new AssertionError(MessageBundleProbe.class.getSimpleName() + " against " + profile.service()
                + ": no @MessageBundle under " + profile.basePackage() + "; every service addresses texts to "
                + "callers and keeps them in bundles (C12.1)");
        }
        for (Class<?> bundle : bundles) {
            bundleFindings(profile, bundle, messages).forEach(detail -> findings.add(bundle.getName(), detail));
        }

        GuardedClasses.of(profile).stream()
            .filter(type -> type.isAnnotatedWith(MessageBundles.LOCALIZED))
            .forEach(type -> findings.add(type.getName(), "is a @Localized bundle, a second set of texts"));
        if (Files.isDirectory(messages)) {
            try (Stream<Path> files = Files.list(messages)) {
                files.map(f -> f.getFileName().toString())
                    .filter(name -> LOCALE_SUFFIX.matcher(name).find())
                    .sorted()
                    .forEach(name -> findings.add(name, "is a bundle file for another locale, a second set of texts"));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        Set<String> reachers = new TreeSet<>(Set.of(capitalised(profile.service()) + "Exception", "SurfaceException"));
        bundles.forEach(bundle -> reachers.add(bundle.getSimpleName()));
        Pattern reachesACaller = Pattern.compile("\\b(" + String.join("|", reachers) + ")\\b|\\b"
            + Pattern.quote(profile.basePackage()) + "\\.adapter\\b");
        Path root = tree.mainJava();
        for (Path file : tree.mainSources()) {
            String layer = tree.layerOf(root, file);
            String name = SourceTree.fqcn(root, file);
            if (SQL_LAYERS.contains(layer)) {
                Matcher reach = reachesACaller.matcher(JavaText.withoutCommentsAndLiterals(SourceTree.text(file)));
                if (reach.find()) {
                    findings.add(name, "writes SQL and reaches a caller through " + reach.group()
                        + "; a package whose statements read as prose reaches no caller");
                }
                continue;
            }
            for (ProseLiterals.Found found : ProseLiterals.in(SourceTree.text(file))) {
                if (!found.within(LOGGER_METHODS, DEVELOPER_NOTES)) {
                    findings.add(name, "line " + found.line() + " holds the sentence \"" + shortened(found.text()) + "\"");
                }
            }
        }

        findings.assertNone("every text addressed to a caller lives in a message bundle of its kind, in one set, and "
                + "nowhere in Java code",
            "Move the text into the bundle file of its kind under " + messages + " and render it through the "
                + "bundle; name the bundle as C12.2 does; keep a sentence in Java only as a note for the log or a "
                + "developer exception.");
    }

    /** What is wrong with one bundle: its kind, its methods, its file. */
    static List<String> bundleFindings(GuardProfile profile, Class<?> bundle, Path messages) {
        List<String> found = new ArrayList<>();
        String name = MessageBundles.name(bundle);
        String kind = KINDS.get(bundle.getSimpleName());
        if (kind == null) {
            found.add("is no kind C12.2 names; the kinds are " + new TreeSet<>(KINDS.keySet()));
        } else if (!kind.equals(name)) {
            found.add("is named '" + name + "', where C12.2 names its file '" + kind + "'");
        }
        if ("StoredTexts".equals(bundle.getSimpleName())
                && !bundle.getPackageName().equals(profile.basePackage() + ".domain")) {
            found.add("lives outside domain, where C12.2 keeps the texts a service writes on its own account");
        }
        for (Method method : MessageBundles.methods(bundle)) {
            Optional<Annotation> message = MessageBundles.annotation(method, MessageBundles.MESSAGE);
            if (message.isEmpty()) {
                found.add(method.getName() + " carries no @Message");
            } else if (!MessageBundles.unset(message.get(), "value")
                    || !MessageBundles.unset(message.get(), "defaultValue")) {
                found.add(method.getName() + " carries its text in Java, in @Message");
            }
        }
        Path file = messages.resolve(name + ".properties");
        if (!Files.isRegularFile(file)) {
            found.add("has no file " + file);
            return found;
        }
        Set<String> methods = MessageBundles.methods(bundle).stream().map(Method::getName)
            .collect(Collectors.toCollection(TreeSet::new));
        Set<String> keys = new TreeSet<>(SourceTree.properties(file).stringPropertyNames());
        if (!methods.equals(keys)) {
            Set<String> missing = new TreeSet<>(methods);
            missing.removeAll(keys);
            Set<String> unrendered = new TreeSet<>(keys);
            unrendered.removeAll(methods);
            found.add(file.getFileName() + " lacks " + missing + " and holds texts no method renders " + unrendered);
        }
        return found;
    }

    private static String capitalised(String service) {
        StringBuilder name = new StringBuilder();
        for (String part : service.split("-")) {
            name.append(part.substring(0, 1).toUpperCase(Locale.ROOT)).append(part.substring(1));
        }
        return name.toString();
    }

    private static String shortened(String text) {
        String flat = text.replaceAll("\\s+", " ").strip();
        return flat.length() > 80 ? flat.substring(0, 80) + "..." : flat;
    }
}
