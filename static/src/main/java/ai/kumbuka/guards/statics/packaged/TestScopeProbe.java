/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.packaged;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.ProbeSettings;
import ai.kumbuka.guards.statics.SourceTree;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

/**
 * The kit reaches a service's build in test scope alone, and its packaged
 * program carries no class of the kit (ADR-0027 C9).
 *
 * <p>The POM half reads the module's POM ({@code pom.xml} under
 * {@code settings.SourceTree.module}) and, where its {@code parent} stands on
 * disk -- at {@code relativePath}, by default {@code ../pom.xml}, and carrying
 * the parent's coordinates -- the parent POM. Every dependency of
 * {@code ai.kumbuka} whose artifact begins with {@code kumbuka-guards}, under
 * {@code dependencies} of the project or of a profile, is declared with the
 * scope {@code test}, written out: a declaration without a scope is compile
 * scope, or takes the scope of a management entry elsewhere, which this probe
 * does not follow, so it is reported. A management entry under
 * {@code dependencyManagement} declares nothing by itself and may leave the
 * scope out; one that names a scope names {@code test}. A property
 * in a group, an artifact or a scope is resolved from the POM's
 * {@code properties} and the project's coordinates; one that does not resolve
 * is reported as unreadable. Dependencies of plugins are not read: they reach
 * no program.
 *
 * <p>The program half reads the packaged program,
 * {@code settings.TestScopeProbe.packaged} (default
 * {@code target/quarkus-app}; several paths separated by commas, relative to
 * the module): a directory is walked, a JAR, WAR or ZIP is read entry by
 * entry, and so is every archive inside it. Reported: an archive named as an
 * artefact of the kit ({@code kumbuka-guards-<artefact>-<version>.jar}, also
 * with the prefix {@code ai.kumbuka.} that Quarkus gives its libraries), and a
 * class of the package {@code ai.kumbuka.guards} in a package the module's main
 * sources ({@code settings.SourceTree.mainJava}) do not declare -- a class in
 * a package of the module's own, compiled from its sources or generated for
 * them by the build, is the module's. A path that does not
 * exist, or a program that holds no class, is reported too: a probe over a
 * missing program would pass whatever the build packs into it.
 *
 * <p>The packaged program exists once the build has run {@code package}: the
 * probe runs in a Surefire execution of its own after it (README.md,
 * "The test scope and the packaged program"). C9 holds for every repository,
 * so the probe admits no departure and runs for every profile.
 */
@ExtendWith(GuardProfileExtension.class)
public final class TestScopeProbe {

    private static final String GROUP = "ai.kumbuka";
    private static final String ARTIFACT_PREFIX = "kumbuka-guards";
    private static final String KIT_PATH = "ai/kumbuka/guards/";
    private static final Pattern PROPERTY = Pattern.compile("\\$\\{([^}]+)}");
    private static final Pattern KIT_ARCHIVE = Pattern.compile("(ai\\.kumbuka\\.)?kumbuka-guards-"
        + "(core|static|probes|templates|harness|board|skeleton|service|router|edition)-[0-9][^/]*\\.jar");

    @Test
    void the_kit_is_declared_in_test_scope_alone(GuardProfile profile) {
        ProbeSettings.of(profile, TestScopeProbe.class.getSimpleName(), "packaged");
        Findings findings = Findings.of(profile, TestScopeProbe.class, "ADR-0027 C9");
        Path module = SourceTree.of(profile).module();
        Path pom = module.resolve("pom.xml");
        if (!Files.isRegularFile(pom)) {
            findings.add(pom.toString(), "does not exist; the probe reads the module's POM from "
                + "settings.SourceTree.module");
        } else {
            Document document = parse(pom);
            dependencies("pom.xml", document, findings);
            parent(pom, document).ifPresent(parent -> dependencies(
                pom.toAbsolutePath().normalize().getParent().relativize(parent).toString().replace('\\', '/'), parse(parent),
                findings));
        }
        findings.assertNoneAdmittingNoDeparture("every artefact of the kit is declared in test scope",
            "Declare the kit's profile artefact with <scope>test</scope>, written out on the declaration itself.");
    }

    @Test
    void the_packaged_program_holds_no_class_of_the_kit(GuardProfile profile) {
        ProbeSettings settings = ProbeSettings.of(profile, TestScopeProbe.class.getSimpleName(), "packaged");
        Findings findings = Findings.of(profile, TestScopeProbe.class, "ADR-0027 C9");
        SourceTree tree = SourceTree.of(profile);
        Set<String> own = ownPackages(tree);
        for (String packaged : settings.list("packaged", List.of("target/quarkus-app"))) {
            Path program = tree.module().resolve(packaged);
            Scan scan = new Scan(own, findings, packaged);
            if (Files.isDirectory(program)) {
                try (Stream<Path> files = Files.walk(program)) {
                    for (Path file : files.filter(Files::isRegularFile).sorted().toList()) {
                        String relative = program.relativize(file).toString().replace('\\', '/');
                        try (InputStream in = Files.newInputStream(file)) {
                            scan.entry(relative, in);
                        }
                    }
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            } else if (Files.isRegularFile(program)) {
                try (InputStream in = Files.newInputStream(program)) {
                    scan.archive("", in);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            } else {
                findings.add(packaged, "does not exist; the probe runs after the build packaged the program, and a "
                    + "missing program is no evidence that the kit stays out of it (set settings.TestScopeProbe"
                    + ".packaged to the program the build packs)");
                continue;
            }
            if (scan.classes == 0) {
                findings.add(packaged, "holds no class; it is no packaged program, and an empty one is no evidence "
                    + "that the kit stays out of it");
            }
        }
        findings.assertNoneAdmittingNoDeparture("the packaged program holds no class of the kit",
            "Keep the kit in test scope, so that the build packs none of it; the kit never reaches an image.");
    }

    /** The packages below {@code ai.kumbuka.guards} the module's main sources declare, as paths. */
    private static Set<String> ownPackages(SourceTree tree) {
        Path root = tree.mainJava();
        Path kit = root.resolve(KIT_PATH);
        if (!Files.isDirectory(kit)) {
            return Set.of();
        }
        Set<String> own = new HashSet<>();
        for (Path file : SourceTree.javaFiles(kit)) {
            own.add(root.relativize(file.getParent()).toString().replace('\\', '/'));
        }
        return own;
    }

    /** What one packaged path holds: its entries, and every archive inside them. */
    private static final class Scan {

        private final Set<String> own;
        private final Findings findings;
        private final String packaged;
        private int classes;

        Scan(Set<String> own, Findings findings, String packaged) {
            this.own = own;
            this.findings = findings;
            this.packaged = packaged;
        }

        void entry(String path, InputStream in) throws IOException {
            String name = path.substring(path.lastIndexOf('/') + 1);
            if (name.endsWith(".class")) {
                classes++;
                kitClass(path).ifPresent(type -> findings.add(packaged + "!" + path, "is the class " + type
                    + " of the kit"));
            } else if (name.endsWith(".jar") || name.endsWith(".war") || name.endsWith(".zip")) {
                if (KIT_ARCHIVE.matcher(name).matches()) {
                    findings.add(packaged + "!" + path, "is an artefact of the kit");
                }
                archive(path, in);
            }
        }

        void archive(String path, InputStream in) throws IOException {
            ZipInputStream zip = new ZipInputStream(in);
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (!entry.isDirectory()) {
                    entry(path.isEmpty() ? entry.getName() : path + "!" + entry.getName(), zip);
                }
            }
        }

        /** The class of the kit an entry is, where it is one: in the kit's package, not in a package of the module. */
        private Optional<String> kitClass(String path) {
            String inner = path.substring(path.lastIndexOf('!') + 1);
            int at = 0;
            if (!inner.startsWith(KIT_PATH)) {
                int nestedAt = inner.indexOf("/" + KIT_PATH);
                if (nestedAt < 0) {
                    return Optional.empty();
                }
                at = nestedAt + 1;
            }
            String type = inner.substring(at, inner.length() - ".class".length());
            String pkg = type.substring(0, type.lastIndexOf('/'));
            return own.contains(pkg) ? Optional.empty() : Optional.of(type.replace('/', '.'));
        }
    }

    /** Reports every declaration of the kit in {@code pom} that is not in test scope, written out. */
    private static void dependencies(String pom, Document document, Findings findings) {
        Map<String, String> properties = properties(document);
        Element project = document.getDocumentElement();
        List<Element> declarations = new ArrayList<>();
        List<Element> managed = new ArrayList<>();
        collect(project, declarations, managed);
        for (Element profiles : children(project, "profiles")) {
            for (Element profile : children(profiles, "profile")) {
                collect(profile, declarations, managed);
            }
        }
        List<Element> all = new ArrayList<>(declarations);
        all.addAll(managed);
        for (Element dependency : all) {
            String group = resolve(text(dependency, "groupId"), properties);
            String artifact = resolve(text(dependency, "artifactId"), properties);
            if (group == null || artifact == null) {
                findings.add(pom + " " + text(dependency, "groupId") + ":" + text(dependency, "artifactId"),
                    "cannot be read: a property in its coordinates does not resolve in this POM");
                continue;
            }
            if (!group.equals(GROUP) || !artifact.startsWith(ARTIFACT_PREFIX)) {
                continue;
            }
            String written = text(dependency, "scope");
            String scope = written == null ? "test" : resolve(written, properties);
            if (written == null && managed.contains(dependency)) {
                continue;
            }
            if (!"test".equals(scope)) {
                findings.add(pom + " " + group + ":" + artifact, written == null
                    ? "is declared without a scope, which is compile scope or the scope a management entry gives it; "
                        + "write <scope>test</scope> on the declaration"
                    : (managed.contains(dependency) ? "is managed in scope " : "is declared in scope ")
                        + (scope == null ? written + " (unresolved)" : scope) + ", not test");
            }
        }
    }

    private static void collect(Element owner, List<Element> declarations, List<Element> managed) {
        for (Element dependencies : children(owner, "dependencies")) {
            declarations.addAll(children(dependencies, "dependency"));
        }
        for (Element management : children(owner, "dependencyManagement")) {
            for (Element dependencies : children(management, "dependencies")) {
                managed.addAll(children(dependencies, "dependency"));
            }
        }
    }

    /** The parent POM, where the module names one that stands on disk with the parent's coordinates. */
    private static Optional<Path> parent(Path pom, Document document) {
        List<Element> parents = children(document.getDocumentElement(), "parent");
        if (parents.isEmpty()) {
            return Optional.empty();
        }
        Element parent = parents.get(0);
        String relative = text(parent, "relativePath");
        if (relative != null && relative.isEmpty()) {
            return Optional.empty();
        }
        Path candidate = pom.toAbsolutePath().getParent().resolve(relative == null ? "../pom.xml" : relative)
            .normalize();
        if (Files.isDirectory(candidate)) {
            candidate = candidate.resolve("pom.xml");
        }
        if (!Files.isRegularFile(candidate)) {
            return Optional.empty();
        }
        Element project = parse(candidate).getDocumentElement();
        boolean same = String.valueOf(text(parent, "artifactId")).equals(text(project, "artifactId"))
            && String.valueOf(text(parent, "groupId")).equals(text(project, "groupId"));
        return same ? Optional.of(candidate) : Optional.empty();
    }

    private static Map<String, String> properties(Document document) {
        Element project = document.getDocumentElement();
        Map<String, String> properties = new HashMap<>();
        for (Element block : children(project, "properties")) {
            Node node = block.getFirstChild();
            for (; node != null; node = node.getNextSibling()) {
                if (node instanceof Element property) {
                    properties.put(property.getTagName(), property.getTextContent().strip());
                }
            }
        }
        List<Element> parents = children(project, "parent");
        String parentGroup = parents.isEmpty() ? null : text(parents.get(0), "groupId");
        String group = Optional.ofNullable(text(project, "groupId")).orElse(parentGroup);
        if (group != null) {
            properties.put("project.groupId", group);
            properties.put("pom.groupId", group);
        }
        if (parentGroup != null) {
            properties.put("project.parent.groupId", parentGroup);
        }
        return properties;
    }

    /** The value with every property resolved, or {@code null} where one does not resolve. */
    private static String resolve(String value, Map<String, String> properties) {
        if (value == null) {
            return null;
        }
        String resolved = value;
        for (int depth = 0; depth < 10; depth++) {
            Matcher m = PROPERTY.matcher(resolved);
            if (!m.find()) {
                return resolved;
            }
            String replacement = properties.get(m.group(1));
            if (replacement == null) {
                return null;
            }
            resolved = resolved.substring(0, m.start()) + replacement + resolved.substring(m.end());
        }
        return null;
    }

    private static List<Element> children(Element parent, String name) {
        List<Element> found = new ArrayList<>();
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && element.getTagName().equals(name)) {
                found.add(element);
            }
        }
        return found;
    }

    private static String text(Element parent, String name) {
        List<Element> found = children(parent, name);
        return found.isEmpty() ? null : found.get(0).getTextContent().strip();
    }

    private static Document parse(Path pom) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setExpandEntityReferences(false);
            return factory.newDocumentBuilder().parse(pom.toFile());
        } catch (ParserConfigurationException | SAXException e) {
            throw new IllegalStateException("the POM " + pom + " cannot be read as XML", e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
