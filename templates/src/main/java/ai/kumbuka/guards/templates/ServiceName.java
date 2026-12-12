/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.templates;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The one rewriting between a canonical source and its copy in a service, and
 * its reversal: the service name, and nothing else (C19.1, "byte-identical
 * across services after the service name").
 *
 * <p>A canonical source is written for the placeholder service
 * {@value #PLACEHOLDER_SERVICE} in the base package {@value #PLACEHOLDER_PACKAGE}.
 * The copy of a service differs from it in exactly these lines:
 *
 * <ol>
 *   <li>a line that begins with {@code package ai.kumbuka.template.},
 *       {@code import ai.kumbuka.template.} or
 *       {@code import static ai.kumbuka.template.} carries the service's base
 *       package in place of {@code ai.kumbuka.template};</li>
 *   <li>the one line {@value #SITE_PREFIX}{@code "template";} -- the constant
 *       {@code SERVICE} of {@code tenancy.TenancyConfigurationGuard} -- carries
 *       the service's name in place of {@code template}.</li>
 * </ol>
 *
 * <p>Every other byte is the canonical source's. The drift probe takes a copy
 * back by {@link #toCanonical} and compares it with the canonical source
 * exactly: a copy that differs anywhere else, or whose site names another
 * service than the profile's, does not come back to the canonical text.
 */
public final class ServiceName {

    /** The base package a canonical source is written in. */
    public static final String PLACEHOLDER_PACKAGE = "ai.kumbuka.template";

    /** The service name a canonical source is written for. */
    public static final String PLACEHOLDER_SERVICE = "template";

    /** The named site, up to its value: the one line that carries the service name as a value. */
    public static final String SITE_PREFIX = "    public static final String SERVICE = ";

    /** The prefix every base package of a service carries. */
    public static final String PLATFORM_PREFIX = "ai.kumbuka.";

    private static final Pattern DECLARATION = Pattern.compile("^(package |import static |import )([a-z0-9_.]+)(.*)$");
    private static final Pattern PACKAGE = Pattern.compile("[a-z_][a-z0-9_]*(\\.[a-z_][a-z0-9_]*)*");
    private static final Pattern SERVICE = Pattern.compile("[a-z][a-z0-9-]*");

    private final String basePackage;
    private final String service;

    private ServiceName(String basePackage, String service) {
        this.basePackage = basePackage;
        this.service = service;
    }

    /**
     * The rewriting for a service: its base package and its name, as its guard
     * profile names them.
     *
     * @throws IllegalArgumentException for a base package that is empty, not a
     *         Java package or not under {@value #PLATFORM_PREFIX}, and for a
     *         service name that is not lower-case letters, digits and hyphens
     */
    public static ServiceName of(String basePackage, String service) {
        if (basePackage == null || basePackage.isBlank()) {
            throw new IllegalArgumentException("the base package is empty; the copies of the canonical sources "
                + "go under the base package the guard profile names");
        }
        if (!PACKAGE.matcher(basePackage).matches() || !basePackage.startsWith(PLATFORM_PREFIX)
                || basePackage.length() == PLATFORM_PREFIX.length()) {
            throw new IllegalArgumentException("the base package '" + basePackage + "' is not a package under "
                + PLATFORM_PREFIX + "; a service of the platform has its base package there (C2.1)");
        }
        if (service == null || !SERVICE.matcher(service).matches()) {
            throw new IllegalArgumentException("the service name '" + service
                + "' is not a service name (lower-case letters, digits and hyphens)");
        }
        return new ServiceName(basePackage, service);
    }

    /** The rewriting that leaves a canonical source as it stands. */
    static ServiceName placeholder() {
        return new ServiceName(PLACEHOLDER_PACKAGE, PLACEHOLDER_SERVICE);
    }

    /** The base package of the service. */
    public String basePackage() {
        return basePackage;
    }

    /** The name of the service. */
    public String service() {
        return service;
    }

    /** The copy of a canonical source for this service. */
    public String toCopy(String canonical) {
        return rewrite(canonical, PLACEHOLDER_PACKAGE, PLACEHOLDER_SERVICE, basePackage, service);
    }

    /** A copy of this service taken back by the reversal of {@link #toCopy}, and nothing more. */
    public String toCanonical(String copy) {
        return rewrite(copy, basePackage, service, PLACEHOLDER_PACKAGE, PLACEHOLDER_SERVICE);
    }

    /** The line of the named site as it stands in a copy for this service. */
    public String site() {
        return siteFor(service);
    }

    /** The line of the named site in a canonical source. */
    public static String canonicalSite() {
        return siteFor(PLACEHOLDER_SERVICE);
    }

    private static String siteFor(String service) {
        return SITE_PREFIX + "\"" + service + "\";";
    }

    private static String rewrite(String text, String fromPackage, String fromService, String toPackage,
                                  String toService) {
        String fromSite = siteFor(fromService);
        String toSite = siteFor(toService);
        List<String> lines = lines(text);
        StringBuilder out = new StringBuilder(text.length() + 64);
        for (String line : lines) {
            out.append(rewriteLine(line, fromPackage, toPackage, fromSite, toSite));
        }
        return out.toString();
    }

    private static String rewriteLine(String line, String fromPackage, String toPackage, String fromSite,
                                      String toSite) {
        String ending = ending(line);
        String body = line.substring(0, line.length() - ending.length());
        String fromValue = fromSite.substring(fromSite.indexOf('"'));
        if (body.endsWith(fromValue)) {
            return body.substring(0, body.length() - fromValue.length()) + toSite.substring(toSite.indexOf('"')) + ending;
        }
        Matcher declaration = DECLARATION.matcher(body);
        if (declaration.matches() && declaration.group(2).startsWith(fromPackage + ".")) {
            return declaration.group(1) + toPackage + declaration.group(2).substring(fromPackage.length())
                + declaration.group(3) + ending;
        }
        return line;
    }

    /** The lines of a text, each with its own line ending; the last one may have none. */
    static List<String> lines(String text) {
        List<String> lines = new ArrayList<>();
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\n') {
                lines.add(text.substring(start, i + 1));
                start = i + 1;
            } else if (c == '\r' && (i + 1 == text.length() || text.charAt(i + 1) != '\n')) {
                lines.add(text.substring(start, i + 1));
                start = i + 1;
            }
        }
        if (start < text.length()) {
            lines.add(text.substring(start));
        }
        return lines;
    }

    private static String ending(String line) {
        if (line.endsWith("\r\n")) {
            return "\r\n";
        }
        if (line.endsWith("\n") || line.endsWith("\r")) {
            return line.substring(line.length() - 1);
        }
        return "";
    }
}
