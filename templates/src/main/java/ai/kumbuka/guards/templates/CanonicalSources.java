/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.templates;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The canonical sources of the kit, read through their checksum list and
 * verified against it.
 *
 * <p>{@code canonical/SHA256SUMS} is the index: every source it lists is read,
 * and its SHA-256 must be the one listed, so a copy is never compared with a
 * source the list does not vouch for. A source is the path below
 * {@code canonical/}, {@code <family>/<package below the base package>/<Class>.java};
 * its copy in a service is the same path without the family, under the base
 * package of the service ({@link CanonicalSource#copyPath}).
 *
 * <p>Read as well, and refused as a defect of the kit: a source that is no
 * {@code .java} file, two sources with one copy path, the placeholder package
 * anywhere but in a package or import declaration, and a named site of the
 * service name that is missing or stands twice ({@link ServiceName}).
 */
public final class CanonicalSources {

    /** The directory of the canonical sources on the class path of the kit. */
    public static final String ROOT = "canonical/";

    private static final Pattern LINE = Pattern.compile("([0-9a-f]{64}) [ *](.+)");
    private static final Pattern DECLARATION = Pattern.compile("^(package|import|import static) .*");

    private final List<CanonicalSource> sources;

    private CanonicalSources(List<CanonicalSource> sources) {
        this.sources = List.copyOf(sources);
    }

    /** The canonical sources this artefact of the kit carries. */
    public static CanonicalSources load() {
        ClassLoader loader = CanonicalSources.class.getClassLoader();
        return read(path -> {
            try (InputStream in = loader.getResourceAsStream(ROOT + path)) {
                if (in == null) {
                    throw new IllegalStateException("the canonical source " + ROOT + path
                        + " is listed in " + ChecksumManifest.MANIFEST + " but not on the class path of the kit");
                }
                return in.readAllBytes();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    /** The canonical sources in {@code directory}, a directory laid out as {@code canonical/}. */
    public static CanonicalSources load(Path directory) {
        return read(path -> {
            try {
                return Files.readAllBytes(directory.resolve(path));
            } catch (IOException e) {
                throw new UncheckedIOException("cannot read the canonical source " + path, e);
            }
        });
    }

    /** Every canonical source, in the order of the checksum list. */
    public List<CanonicalSource> all() {
        return sources;
    }

    private static CanonicalSources read(Function<String, byte[]> files) {
        String manifest = new String(files.apply(ChecksumManifest.MANIFEST), StandardCharsets.UTF_8);
        List<CanonicalSource> sources = new ArrayList<>();
        int sites = 0;
        for (String line : manifest.split("\n")) {
            if (line.isEmpty()) {
                continue;
            }
            Matcher m = LINE.matcher(line);
            if (!m.matches()) {
                throw new IllegalStateException(ChecksumManifest.MANIFEST + ": '" + line
                    + "' is not in the line format of sha256sum");
            }
            String path = m.group(2);
            byte[] bytes = files.apply(path);
            if (!m.group(1).equals(sha256(bytes))) {
                throw new IllegalStateException("the canonical source " + path + " differs from its checksum in "
                    + ChecksumManifest.MANIFEST + "; the kit is built from a source its list does not vouch for");
            }
            CanonicalSource source = CanonicalSource.of(path, new String(bytes, StandardCharsets.UTF_8));
            if (sources.stream().anyMatch(s -> s.copyPath().equals(source.copyPath()))) {
                throw new IllegalStateException("two canonical sources have the copy path " + source.copyPath());
            }
            sites += check(source);
            sources.add(source);
        }
        if (sites != 1) {
            throw new IllegalStateException("the canonical sources carry " + sites + " named sites of the service "
                + "name ('" + ServiceName.canonicalSite() + "'); there is exactly one");
        }
        return new CanonicalSources(sources);
    }

    private static int check(CanonicalSource source) {
        int sites = 0;
        String[] lines = source.text().split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (line.equals(ServiceName.canonicalSite())) {
                sites++;
            } else if (line.contains(ServiceName.PLACEHOLDER_PACKAGE) && !DECLARATION.matcher(line).matches()) {
                throw new IllegalStateException(source.path() + " line " + (i + 1) + " names the placeholder package "
                    + ServiceName.PLACEHOLDER_PACKAGE + " outside a package or import declaration, where no copy "
                    + "would carry the service's own");
            }
        }
        return sites;
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("the JDK provides no SHA-256", e);
        }
    }
}
