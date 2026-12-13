/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.board;

import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

/**
 * The reports Surefire and Failsafe wrote for the probes of a build, one
 * {@code TEST-<class>.xml} per probe class and report directory, read from the
 * report directories of the build.
 *
 * <p>Only a report of this build counts: one whose file was last written
 * before the build began ({@code since}) was left by an earlier build and is
 * no evidence that the probe ran now. Where several reports of this build
 * stand for one probe, in several of the directories, every one of them is
 * read, and the probe passes only where each of them passes.
 */
final class ProbeReports {

    /** What the report of one probe says. */
    enum Verdict {

        /** Every test of the probe ran and passed. */
        PASSED,

        /** A test failed or ended in an error, or the report holds no test. */
        FAILED,

        /** No test failed and at least one was skipped. */
        SKIPPED,

        /**
         * No report of the probe from this build stands in any of the
         * directories: it did not run, whatever an earlier build left.
         */
        NOT_RUN
    }

    /**
     * The outcome of one probe.
     *
     * @param verdict what its report says
     * @param detail  the reason of a skip, or what failed; empty where it passed
     */
    record Outcome(Verdict verdict, String detail) {
    }

    private final List<Path> directories;
    private final Instant since;

    /**
     * The reports in {@code directories} that were written at or after
     * {@code since}, the moment the build began.
     */
    ProbeReports(List<Path> directories, Instant since) {
        this.directories = List.copyOf(directories);
        this.since = since;
    }

    /**
     * The outcome of the probe of the fully qualified class name {@code
     * className}, from every report of it this build wrote: failed where one
     * of them fails, skipped where none fails and one skips, passed only where
     * every one passes.
     */
    Outcome outcome(String className) {
        List<Path> reports = directories.stream()
            .map(directory -> directory.resolve("TEST-" + className + ".xml"))
            .filter(Files::isRegularFile)
            .toList();
        List<Path> current = reports.stream().filter(this::ofThisBuild).toList();
        if (current.isEmpty()) {
            return new Outcome(Verdict.NOT_RUN, reports.isEmpty()
                ? "no report under " + directories
                : "no report of this build, only reports written before it began at " + since + ": " + reports);
        }
        List<Outcome> outcomes = current.stream().map(ProbeReports::read).toList();
        for (Verdict verdict : List.of(Verdict.FAILED, Verdict.SKIPPED)) {
            for (int i = 0; i < outcomes.size(); i++) {
                if (outcomes.get(i).verdict() == verdict) {
                    return current.size() == 1 ? outcomes.get(i)
                        : new Outcome(verdict, outcomes.get(i).detail() + " (" + current.get(i) + ", one of "
                            + current.size() + " reports of the probe)");
                }
            }
        }
        return new Outcome(Verdict.PASSED, "");
    }

    /** Whether {@code report} was written by this build: not before it began. */
    private boolean ofThisBuild(Path report) {
        try {
            return !Files.getLastModifiedTime(report).toInstant().isBefore(since);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** What one report says. */
    private static Outcome read(Path report) {
        Element suite = parse(report).getDocumentElement();
        int tests = count(suite, "tests");
        int failed = count(suite, "failures") + count(suite, "errors");
        int skipped = count(suite, "skipped");
        if (failed > 0) {
            return new Outcome(Verdict.FAILED, failed + " of " + tests + " test(s) failed");
        }
        if (tests == 0) {
            return new Outcome(Verdict.FAILED, "the report holds no test");
        }
        if (skipped > 0) {
            return new Outcome(Verdict.SKIPPED, skipReason(suite));
        }
        return new Outcome(Verdict.PASSED, "");
    }

    /**
     * The reason of a skip: the {@code message} of a {@code skipped} element, as
     * Surefire writes it for a disabled test; else, as it writes it for a test
     * aborted by an assumption, the first line of the element's text without the
     * type of the exception that aborted it.
     */
    private static String skipReason(Element suite) {
        NodeList skipped = suite.getElementsByTagName("skipped");
        for (int i = 0; i < skipped.getLength(); i++) {
            Element element = (Element) skipped.item(i);
            String message = element.getAttribute("message");
            if (!message.isBlank()) {
                return message.strip();
            }
            String text = element.getTextContent().strip();
            if (!text.isEmpty()) {
                String first = text.lines().findFirst().orElse("").strip();
                String type = element.getAttribute("type");
                if (!type.isBlank() && first.startsWith(type + ":")) {
                    first = first.substring(type.length() + 1).strip();
                }
                if (!first.isEmpty()) {
                    return first;
                }
            }
        }
        return "skipped without a reason in its report";
    }

    private static int count(Element suite, String attribute) {
        String value = suite.getAttribute(attribute);
        return value.isBlank() ? 0 : Integer.parseInt(value.strip());
    }

    private static org.w3c.dom.Document parse(Path report) {
        try {
            return builder().parse(report.toFile());
        } catch (SAXException e) {
            throw new IllegalStateException(report + " is no readable test report: " + e.getMessage(), e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A parser that reads no document type and no external entity. */
    private static DocumentBuilder builder() {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            return factory.newDocumentBuilder();
        } catch (ParserConfigurationException e) {
            throw new IllegalStateException("no XML parser of the platform reads the reports safely", e);
        }
    }
}
