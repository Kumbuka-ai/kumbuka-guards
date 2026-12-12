/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.templates;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Verifies a directory of canonical sources against its {@code SHA256SUMS}.
 *
 * <p>The list is in the line format of {@code sha256sum}: the hash, two spaces
 * (or a space and an asterisk for binary mode), and the path relative to the
 * directory. {@link #MANIFEST} and {@link #README} are not canonical sources and
 * are not listed.
 */
public final class ChecksumManifest {

    /** The checksum list of a directory of canonical sources. */
    public static final String MANIFEST = "SHA256SUMS";

    /** The description of the directory, which is no canonical source. */
    public static final String README = "README.md";

    private static final Pattern LINE = Pattern.compile("([0-9a-f]{64}) [ *](.+)");
    private static final Set<String> NOT_LISTED = Set.of(MANIFEST, README);

    private ChecksumManifest() {
    }

    /**
     * Every discrepancy between {@code directory} and its checksum list: a
     * malformed or repeated line, a listed file that is missing or differs, and
     * a file that is not listed. Empty when the list and the files agree.
     */
    public static List<String> verify(Path directory) {
        List<String> discrepancies = new ArrayList<>();
        Map<String, String> listed = read(directory.resolve(MANIFEST), discrepancies);
        listed.forEach((path, expected) -> {
            Path file = directory.resolve(path);
            if (!Files.isRegularFile(file)) {
                discrepancies.add(path + ": listed in " + MANIFEST + " but missing");
            } else if (!expected.equals(sha256(file))) {
                discrepancies.add(path + ": content differs from its checksum in " + MANIFEST);
            }
        });
        for (String path : files(directory)) {
            if (!listed.containsKey(path)) {
                discrepancies.add(path + ": present but not listed in " + MANIFEST);
            }
        }
        return discrepancies;
    }

    /** The SHA-256 of {@code file}, as lower-case hex. */
    public static String sha256(Path file) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("the JDK provides no SHA-256", e);
        }
    }

    private static Map<String, String> read(Path manifest, List<String> discrepancies) {
        Map<String, String> listed = new LinkedHashMap<>();
        List<String> lines;
        try {
            lines = Files.readAllLines(manifest, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read " + manifest, e);
        }
        for (int i = 0; i < lines.size(); i++) {
            Matcher m = LINE.matcher(lines.get(i));
            if (!m.matches()) {
                discrepancies.add(MANIFEST + " line " + (i + 1) + ": not in the line format of sha256sum");
            } else if (listed.putIfAbsent(m.group(2), m.group(1)) != null) {
                discrepancies.add(MANIFEST + " line " + (i + 1) + ": " + m.group(2) + " is listed twice");
            }
        }
        return listed;
    }

    private static List<String> files(Path directory) {
        try (Stream<Path> walk = Files.walk(directory)) {
            return walk.filter(Files::isRegularFile)
                .map(file -> directory.relativize(file).toString().replace('\\', '/'))
                .filter(path -> !NOT_LISTED.contains(path))
                .sorted()
                .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
