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
import java.util.List;
import java.util.Optional;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

/**
 * The reports Surefire and Failsafe wrote for the probes of a build, one
 * {@code TEST-<class>.xml} per probe class, read from the report directories
 * of the build.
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

        /** No report of the probe stands in any of the directories: it did not run. */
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

    ProbeReports(List<Path> directories) {
        this.directories = List.copyOf(directories);
    }

    /** The outcome of the probe of the fully qualified class name {@code className}. */
    Outcome outcome(String className) {
        Optional<Path> report = directories.stream()
            .map(directory -> directory.resolve("TEST-" + className + ".xml"))
            .filter(Files::isRegularFile)
            .findFirst();
        if (report.isEmpty()) {
            return new Outcome(Verdict.NOT_RUN, "no report under " + directories);
        }
        Element suite = parse(report.get()).getDocumentElement();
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
