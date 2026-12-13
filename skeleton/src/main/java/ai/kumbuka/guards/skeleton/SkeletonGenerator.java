/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.skeleton;

import ai.kumbuka.guards.templates.CanonicalSources;
import ai.kumbuka.guards.templates.ServiceName;
import ai.kumbuka.guards.templates.TemplateSync;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystemAlreadyExistsException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Writes the skeleton of a new service: the tool of the module {@code skeleton}.
 *
 * <p>From a service name, a base package and a target directory it writes the
 * repository tree of the template ({@code skeleton/template/} on the class
 * path), every file without its suffix {@value #SUFFIX} and with its
 * placeholders replaced, and the copies of the canonical sources of
 * {@code kumbuka-guards-templates} into {@code backend/src/main/java}, written by
 * {@link TemplateSync}. The template carries no copy: the copies are written
 * first and the template after them, so a copy the template carried by hand
 * would stand in the written tree, where the drift probe of its build reports
 * it, rather than vanish unseen. It works without the network and
 * refuses a target directory that is not empty, a service name that is not one
 * word of lower-case letters (the form C5.3 gives {@code service} and
 * {@code scheme}), and a base package that is no Java
 * package under {@code ai.kumbuka.}. A placeholder the template carries and the
 * tool does not know is refused as well, so no placeholder stands in a tree it
 * wrote.
 *
 * <pre>
 * java -cp kumbuka-guards-skeleton.jar:kumbuka-guards-templates.jar:kumbuka-guards-core.jar:... \
 *     ai.kumbuka.guards.skeleton.SkeletonGenerator \
 *     --service sample --base-package ai.kumbuka.sample --target ../kumbuka-sample
 * </pre>
 *
 * <p>Arguments: {@code --service}, {@code --base-package} and {@code --target}
 * are required; {@code --artifact-id} is optional and defaults to
 * {@code kumbuka-<service>}, which is also the repository the board entry names.
 * Every written file is reported on a line of its own, {@code written <path>}.
 */
public final class SkeletonGenerator {

    /** The root of the template on the class path. */
    public static final String TEMPLATE_ROOT = "skeleton/template";

    /** The suffix every file of the template carries and no written file does. */
    public static final String SUFFIX = ".tmpl";

    /** The directory of the service's main sources in the tree, relative to the target. */
    public static final String SOURCE_ROOT = "backend/src/main/java";

    /** Any placeholder of the template: two at signs, a name, two at signs. */
    public static final Pattern PLACEHOLDER = Pattern.compile("@@([A-Za-z]+)@@");

    private static final Pattern SERVICE = Pattern.compile("[a-z]{1,30}");
    private static final Pattern ARTIFACT = Pattern.compile("[a-z][a-z0-9]*(-[a-z0-9]+)*");
    private static final Pattern IDENTIFIER = Pattern.compile("[a-z_][a-z0-9_]*");
    private static final Set<String> KEYWORDS = Set.of("abstract", "assert", "boolean", "break", "byte", "case",
        "catch", "char", "class", "const", "continue", "default", "do", "double", "else", "enum", "extends", "false",
        "final", "finally", "float", "for", "goto", "if", "implements", "import", "instanceof", "int", "interface",
        "long", "native", "new", "null", "package", "private", "protected", "public", "return", "short", "static",
        "strictfp", "super", "switch", "synchronized", "this", "throw", "throws", "transient", "true", "try", "void",
        "volatile", "while", "_");
    private static final Set<String> RESERVED_SERVICES = Set.of("declaration", "whoami", "admin");

    private SkeletonGenerator() {
    }

    /** What the tool writes: the service, its base package, its artefact and where the tree goes. */
    public record Request(String service, String basePackage, String artifactId, Path target) {

        /** A request with the artefact id of the default, {@code kumbuka-<service>}. */
        public static Request of(String service, String basePackage, Path target) {
            return new Request(service, basePackage, "kumbuka-" + service, target);
        }
    }

    /** Runs the tool; a refusal ends the process with status 1 and its reason. */
    public static void main(String[] args) {
        try {
            run(args, System.out);
        } catch (IllegalArgumentException | IllegalStateException | UncheckedIOException refused) {
            System.err.println("SkeletonGenerator refused: " + refused.getMessage());
            System.exit(1);
        }
    }

    /** Runs the tool with {@code args}, reporting each written file to {@code out}. */
    static List<Path> run(String[] args, PrintStream out) {
        Map<String, String> values = new LinkedHashMap<>();
        for (int i = 0; i < args.length; i += 2) {
            String name = args[i];
            if (!Set.of("--service", "--base-package", "--target", "--artifact-id").contains(name)) {
                throw new IllegalArgumentException("unknown argument '" + name + "'; the tool takes --service <name>, "
                    + "--base-package <package>, --target <dir> and --artifact-id <id>");
            }
            if (i + 1 >= args.length || args[i + 1].isBlank()) {
                throw new IllegalArgumentException(name + " needs a value");
            }
            values.put(name, args[i + 1]);
        }
        for (String required : List.of("--service", "--base-package", "--target")) {
            if (!values.containsKey(required)) {
                throw new IllegalArgumentException(required + " is required");
            }
        }
        String service = values.get("--service");
        Request request = new Request(service, values.get("--base-package"),
            values.getOrDefault("--artifact-id", "kumbuka-" + service), Path.of(values.get("--target")));
        List<Path> written = generate(request);
        written.forEach(path -> out.println("written " + path));
        return written;
    }

    /**
     * Writes the tree of {@code request} and answers every file written, the
     * copies of the canonical sources among them.
     */
    public static List<Path> generate(Request request) {
        Map<String, String> placeholders = placeholders(request);
        refuseOccupied(request.target());
        Map<Path, String> rendered = new LinkedHashMap<>();
        for (Map.Entry<String, String> file : template().entrySet()) {
            String relative = replace(file.getKey(), placeholders, file.getKey());
            relative = relative.substring(0, relative.length() - SUFFIX.length());
            rendered.put(request.target().resolve(relative), replace(file.getValue(), placeholders, file.getKey()));
        }
        ServiceName name = ServiceName.of(request.basePackage(), request.service());
        List<Path> written = new ArrayList<>();
        TemplateSync.sync(name, request.target().resolve(SOURCE_ROOT), CanonicalSources.load())
            .forEach(copy -> written.add(copy.path()));
        rendered.forEach((target, text) -> {
            write(target, text);
            if (!written.contains(target)) {
                written.add(target);
            }
        });
        return written;
    }

    /** The value of every placeholder the template may carry, for {@code request}; refuses a value out of form. */
    static Map<String, String> placeholders(Request request) {
        String service = request.service();
        if (service == null || !SERVICE.matcher(service).matches() || RESERVED_SERVICES.contains(service)) {
            throw new IllegalArgumentException("the service name '" + service + "' is no service name of the "
                + "skeleton: one word of lower-case letters, at most 30, and none of "
                + RESERVED_SERVICES + "; it names the tools (<service>_<verb>), the schema, the roles and the "
                + "variables <SERVICE>_*");
        }
        String basePackage = request.basePackage();
        ServiceName.of(basePackage, service);
        for (String segment : basePackage.split("\\.")) {
            if (!IDENTIFIER.matcher(segment).matches() || KEYWORDS.contains(segment)) {
                throw new IllegalArgumentException("the base package '" + basePackage + "' holds the segment '"
                    + segment + "', which is no Java identifier");
            }
        }
        if (request.artifactId() == null || !ARTIFACT.matcher(request.artifactId()).matches()) {
            throw new IllegalArgumentException("the artefact id '" + request.artifactId() + "' is not lower-case "
                + "words joined by hyphens");
        }
        Properties versions = versions();
        Map<String, String> values = new TreeMap<>();
        values.put("service", service);
        values.put("Service", service.substring(0, 1).toUpperCase(Locale.ROOT) + service.substring(1));
        values.put("SERVICE", service.toUpperCase(Locale.ROOT));
        values.put("package", basePackage);
        values.put("packagePath", basePackage.replace('.', '/'));
        values.put("artifactId", request.artifactId());
        for (String key : versions.stringPropertyNames()) {
            values.put(key, versions.getProperty(key));
        }
        return values;
    }

    /** The template: every file under {@value #TEMPLATE_ROOT}, by its path below it, with its text. */
    static Map<String, String> template() {
        URL root = SkeletonGenerator.class.getClassLoader().getResource(TEMPLATE_ROOT);
        if (root == null) {
            throw new IllegalStateException("the template " + TEMPLATE_ROOT + " is not on the class path; run the tool "
                + "with the artefact kumbuka-guards-skeleton on it");
        }
        try {
            URI uri = root.toURI();
            if ("jar".equals(uri.getScheme())) {
                FileSystem jar;
                try {
                    jar = FileSystems.newFileSystem(uri, Map.of());
                } catch (FileSystemAlreadyExistsException open) {
                    jar = FileSystems.getFileSystem(uri);
                }
                return read(jar.provider().getPath(uri));
            }
            return read(Path.of(uri));
        } catch (URISyntaxException | IOException e) {
            throw new IllegalStateException("the template " + root + " cannot be read", e);
        }
    }

    private static Map<String, String> read(Path root) throws IOException {
        Map<String, String> files = new TreeMap<>();
        try (Stream<Path> walk = Files.walk(root)) {
            for (Path file : walk.filter(Files::isRegularFile).toList()) {
                String relative = root.relativize(file).toString().replace('\\', '/');
                if (!relative.endsWith(SUFFIX)) {
                    throw new IllegalStateException("the template holds " + relative + ", which lacks the suffix "
                        + SUFFIX + " every file of the template carries");
                }
                files.put(relative, Files.readString(file, StandardCharsets.UTF_8));
            }
        }
        if (files.isEmpty()) {
            throw new IllegalStateException("the template " + root + " holds no file");
        }
        return files;
    }

    private static Properties versions() {
        Properties versions = new Properties();
        try (InputStream in = SkeletonGenerator.class.getClassLoader()
                .getResourceAsStream("skeleton/versions.properties")) {
            if (in == null) {
                throw new IllegalStateException("skeleton/versions.properties is not on the class path");
            }
            versions.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return versions;
    }

    /** {@code text} with every placeholder replaced; a placeholder without a value is refused, naming {@code where}. */
    static String replace(String text, Map<String, String> values, String where) {
        Matcher placeholder = PLACEHOLDER.matcher(text);
        StringBuilder out = new StringBuilder(text.length());
        while (placeholder.find()) {
            String value = values.get(placeholder.group(1));
            if (value == null) {
                throw new IllegalStateException("the template file " + where + " carries the placeholder "
                    + placeholder.group() + ", which the tool does not know; it knows " + values.keySet());
            }
            placeholder.appendReplacement(out, Matcher.quoteReplacement(value));
        }
        placeholder.appendTail(out);
        return out.toString();
    }

    private static void refuseOccupied(Path target) {
        if (Files.isRegularFile(target)) {
            throw new IllegalStateException("the target " + target.toAbsolutePath().normalize() + " is a file; the "
                + "skeleton is written into an empty or new directory");
        }
        if (Files.isDirectory(target)) {
            try (Stream<Path> entries = Files.list(target)) {
                if (entries.findAny().isPresent()) {
                    throw new IllegalStateException("the target " + target.toAbsolutePath().normalize() + " is not "
                        + "empty; the skeleton is written into an empty or new directory and overwrites nothing");
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    private static void write(Path target, String text) {
        try {
            Files.createDirectories(target.getParent());
            Files.writeString(target, text, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot write " + target, e);
        }
    }
}
