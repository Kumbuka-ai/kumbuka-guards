/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.templates;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfiles;

import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Writes the copies of the canonical sources into a service: the sync tool.
 *
 * <p>For the base package and the service name of the guard profile, every
 * canonical source is rewritten by {@link ServiceName#toCopy} and written to
 * {@code <source root>/<base package as a path>/<copy path>}, the path the
 * drift probe reads it from. A copy that differs is overwritten; a copy that
 * is already the canonical source's is left as it is, so a second run writes
 * nothing. Nothing outside those paths is written, and nothing is deleted.
 *
 * <p>The paths are confined to the source root before anything is written:
 * where an element of a copy's path below the source root is a symbolic link,
 * or the real path of the copy's nearest existing element lies outside the
 * real path of the source root, the tool refuses and writes no copy at all,
 * so that no link in the tree of a service can turn a write outwards.
 *
 * <p>Run from the module directory of a service, through the test class path
 * on which the service's profile artefact puts this module:
 *
 * <pre>
 * mvn org.codehaus.mojo:exec-maven-plugin:3.5.0:java \
 *     -Dexec.mainClass=ai.kumbuka.guards.templates.TemplateSync -Dexec.classpathScope=test
 * </pre>
 *
 * <p>Arguments, both optional: {@code --profile <file>} (default
 * {@code src/test/resources/kumbuka-guards.yaml}) and {@code --source-root <dir>}
 * (default {@code src/main/java}), both relative to the working directory.
 * Every written file is reported on a line of its own, {@code written <path>};
 * a copy left as it stood is reported as {@code unchanged <path>}.
 */
public final class TemplateSync {

    /** The profile a service carries, relative to its module directory. */
    public static final String DEFAULT_PROFILE = "src/test/resources/" + GuardProfiles.DEFAULT_RESOURCE;

    /** The root of a service's main sources, relative to its module directory. */
    public static final String DEFAULT_SOURCE_ROOT = "src/main/java";

    private TemplateSync() {
    }

    /** What the tool did with one copy. */
    public enum Outcome {
        /** The copy was missing or differed, and was written. */
        WRITTEN,
        /** The copy was already the canonical source's, and was left as it stood. */
        UNCHANGED
    }

    /** What the tool did with the copy at {@code path}. */
    public record Copy(Path path, Outcome outcome) {
    }

    /** Runs the tool; a refusal ends the process with status 1 and its reason. */
    public static void main(String[] args) {
        try {
            run(args, System.out);
        } catch (IllegalArgumentException | IllegalStateException | UncheckedIOException refused) {
            System.err.println("TemplateSync refused: " + refused.getMessage());
            System.exit(1);
        }
    }

    /** Runs the tool with {@code args}, reporting each copy to {@code out}. */
    static List<Copy> run(String[] args, PrintStream out) {
        Path profileFile = Path.of(DEFAULT_PROFILE);
        Path sourceRoot = Path.of(DEFAULT_SOURCE_ROOT);
        for (int i = 0; i < args.length; i++) {
            String value = i + 1 < args.length ? args[i + 1] : null;
            switch (args[i]) {
                case "--profile" -> profileFile = Path.of(required(args[i], value));
                case "--source-root" -> sourceRoot = Path.of(required(args[i], value));
                default -> throw new IllegalArgumentException("unknown argument '" + args[i]
                    + "'; the tool takes --profile <file> and --source-root <dir>");
            }
            i++;
        }
        GuardProfile profile = GuardProfiles.load(profileFile);
        List<Copy> copies = sync(ServiceName.of(profile.basePackage(), profile.service()), sourceRoot,
            CanonicalSources.load());
        copies.forEach(copy -> out.println(copy.outcome().name().toLowerCase(Locale.ROOT) + " "
            + copy.path()));
        return copies;
    }

    /**
     * Writes the copy of every source in {@code sources} for {@code name} under
     * {@code sourceRoot}, and answers what was done with each.
     */
    public static List<Copy> sync(ServiceName name, Path sourceRoot, CanonicalSources sources) {
        if (Files.exists(sourceRoot) && !Files.isDirectory(sourceRoot)) {
            throw new IllegalStateException("the source root " + sourceRoot.toAbsolutePath().normalize()
                + " is no directory; run the tool from the module directory of the service");
        }
        for (CanonicalSource source : sources.all()) {
            confine(sourceRoot, copyPath(sourceRoot, name, source));
        }
        List<Copy> copies = new ArrayList<>();
        for (CanonicalSource source : sources.all()) {
            Path target = copyPath(sourceRoot, name, source);
            byte[] copy = name.toCopy(source.text()).getBytes(StandardCharsets.UTF_8);
            try {
                if (Files.isRegularFile(target) && Arrays.equals(Files.readAllBytes(target), copy)) {
                    copies.add(new Copy(target, Outcome.UNCHANGED));
                    continue;
                }
                Files.createDirectories(target.getParent());
                Files.write(target, copy);
            } catch (IOException e) {
                throw new UncheckedIOException("cannot write the copy " + target, e);
            }
            copies.add(new Copy(target, Outcome.WRITTEN));
        }
        return copies;
    }

    /**
     * Refuses {@code target} where a write to it could leave {@code sourceRoot}:
     * where an element of its path below the root, the file itself included,
     * is a symbolic link, or where the real path of its nearest existing
     * element lies outside the real path of the root. The root itself may be
     * reached through a link; it is the measure.
     */
    static void confine(Path sourceRoot, Path target) {
        Path root = sourceRoot.toAbsolutePath().normalize();
        Path file = target.toAbsolutePath().normalize();
        if (!file.startsWith(root)) {
            throw new IllegalStateException("the copy " + file + " lies outside the source root " + root
                + "; the tool writes nothing");
        }
        if (!Files.exists(root)) {
            return;
        }
        Path realRoot;
        try {
            realRoot = root.toRealPath();
        } catch (IOException e) {
            throw new UncheckedIOException("cannot resolve the source root " + root, e);
        }
        Path existing = root;
        for (Path element : root.relativize(file)) {
            Path next = existing.resolve(element);
            if (Files.isSymbolicLink(next)) {
                throw new IllegalStateException("the path of the copy " + file + " runs through the symbolic link "
                    + next + "; the tool writes nothing through a link and wrote no copy");
            }
            if (!Files.exists(next, LinkOption.NOFOLLOW_LINKS)) {
                break;
            }
            existing = next;
        }
        Path realExisting;
        try {
            realExisting = existing.toRealPath();
        } catch (IOException e) {
            throw new UncheckedIOException("cannot resolve " + existing, e);
        }
        if (!realExisting.startsWith(realRoot)) {
            throw new IllegalStateException("the copy " + file + " resolves to " + realExisting
                + ", outside the source root " + realRoot + "; the tool wrote no copy");
        }
    }

    /** Where the copy of {@code source} stands for {@code name} under {@code sourceRoot}. */
    public static Path copyPath(Path sourceRoot, ServiceName name, CanonicalSource source) {
        return sourceRoot.resolve(name.basePackage().replace('.', '/')).resolve(source.copyPath());
    }

    private static String required(String argument, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(argument + " needs a value");
        }
        return value;
    }
}
