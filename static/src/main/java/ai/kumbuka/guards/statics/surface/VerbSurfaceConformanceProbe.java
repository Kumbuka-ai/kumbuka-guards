/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.surface;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.GuardedClasses;
import ai.kumbuka.guards.statics.ProbeSettings;
import ai.kumbuka.guards.statics.ServiceClasses;
import ai.kumbuka.guards.statics.SourceTree;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Every built route is a route one of the two declaration files names, and
 * every declared route is built (C1.6, C3.5). <strong>Conditional:</strong>
 * for a service that keeps scope vocabulary through an administration
 * surface.
 *
 * <p>The condition is the switch
 * {@code settings.VerbSurfaceConformanceProbe.administrationSurface: true} in
 * the profile. Where it is not set, the probe does not run and says so in the
 * report: it is aborted with the reason, which Surefire reports as skipped,
 * never as passed. A service that carries {@code surface.AdministrationSurface}
 * and does not set the switch fails instead, because the condition is a fact
 * of its tree and not a choice of its profile.
 *
 * <p>With the switch set, the expectation is the two files of C1.6, held in
 * the test tree and never derived from the code: {@code verb-surface.tsv} and
 * {@code administration-surface.tsv}, tab-separated with a header row, read
 * by their columns {@code class}, {@code method} and {@code path}. The routes
 * of the verb file are its rows of the classes {@code routeClasses}; every row
 * of the administration file is a route. The built routes are read from the
 * compiled classes, as JAX-RS reads them: a class with {@code @Path}, each of
 * its methods with an annotation that carries {@code @HttpMethod}, a template
 * parameter written as its name. Held:
 *
 * <ol>
 *   <li>closure: no built route is in neither file;</li>
 *   <li>coverage: every declared route is built;</li>
 *   <li>every route of the administration file stands under
 *       {@code /api/{scope}/admin/}, and no route of the verb file does;</li>
 *   <li>the administration surface is present.</li>
 * </ol>
 *
 * <p>Settings: {@code administrationSurface} (the switch), {@code verbSurface}
 * (default {@code src/test/resources/verb-surface.tsv}),
 * {@code administrationDeclaration} (default
 * {@code src/test/resources/administration-surface.tsv}), both relative to the
 * module directory, {@code routeClasses} (default {@code binding, extension}),
 * {@code minimumRoutes} (default 1). The contract closes the routes of a
 * service against the two files, so this probe admits no declared departure.
 */
@ExtendWith(GuardProfileExtension.class)
public final class VerbSurfaceConformanceProbe {

    /** The literal segment C3.5 reserves for the administration surface. */
    public static final String ADMIN_PREFIX = "/api/{scope}/admin/";

    private static final String PATH = "jakarta.ws.rs.Path";
    private static final String HTTP_METHOD = "jakarta.ws.rs.HttpMethod";
    private static final Pattern TEMPLATE = Pattern.compile("\\{(\\w+)\\s*:[^{}]*}");

    @Test
    void every_built_route_is_declared_and_every_declared_route_is_built(GuardProfile profile) {
        ProbeSettings settings = settings(profile);
        JavaClasses classes = GuardedClasses.of(profile);
        String administration = profile.basePackage() + ".surface.AdministrationSurface";
        if (!keepsAnAdministrationSurface(profile)) {
            if (classes.contain(administration)) {
                throw new AssertionError(VerbSurfaceConformanceProbe.class.getSimpleName() + " against "
                    + profile.service() + ": the service carries " + administration + " and its profile does not "
                    + "set settings.VerbSurfaceConformanceProbe.administrationSurface: true; a service that keeps "
                    + "scope vocabulary is held to both declaration files (C1.6, C3.5)");
            }
            Assumptions.abort("not run against " + profile.service() + ": the profile declares no administration "
                + "surface (settings.VerbSurfaceConformanceProbe.administrationSurface is not true), and C1.6 and "
                + "C3.5 hold this closure for a service that keeps scope vocabulary");
        }
        Findings findings = Findings.of(profile, VerbSurfaceConformanceProbe.class, "C1.6, C3.5");
        if (!classes.contain(administration)) {
            findings.add(administration, "is absent, and the profile says the service keeps scope vocabulary");
        }
        Path module = SourceTree.of(profile).module();
        List<String> routeClasses = settings.list("routeClasses", List.of("binding", "extension"));
        Set<String> verbRoutes = routes(module.resolve(settings.string("verbSurface",
            "src/test/resources/verb-surface.tsv")), routeClasses);
        Set<String> adminRoutes = routes(module.resolve(settings.string("administrationDeclaration",
            "src/test/resources/administration-surface.tsv")), null);
        Map<String, String> built = builtRoutes(classes);
        int minimum = settings.integer("minimumRoutes", 1);
        if (built.size() < minimum) {
            throw new AssertionError(VerbSurfaceConformanceProbe.class.getSimpleName() + " against "
                + profile.service() + ": found " + built.size() + " built route(s), fewer than the floor of "
                + minimum + "; a closure over too few routes passes for the wrong reason");
        }
        built.forEach((route, where) -> {
            if (!verbRoutes.contains(route) && !adminRoutes.contains(route)) {
                findings.add(route, "is built in " + where + " and declared in neither file");
            }
        });
        verbRoutes.stream().filter(route -> !built.containsKey(route))
            .forEach(route -> findings.add(route, "is declared in the verb surface and not built"));
        adminRoutes.stream().filter(route -> !built.containsKey(route))
            .forEach(route -> findings.add(route, "is declared in the administration surface and not built"));
        adminRoutes.stream().filter(route -> !pathOf(route).startsWith(ADMIN_PREFIX))
            .forEach(route -> findings.add(route, "is a route of the administration surface outside " + ADMIN_PREFIX));
        verbRoutes.stream().filter(route -> pathOf(route).contains("/admin"))
            .forEach(route -> findings.add(route, "is a route of the verb surface under the reserved segment admin"));
        findings.assertNoneAdmittingNoDeparture("every built route is a row of verb-surface.tsv or "
                + "administration-surface.tsv, and every row is built",
            "Declare the route in the file of the surface it belongs to, or remove it; the administration surface "
                + "lives under " + ADMIN_PREFIX + "... and nowhere else.");
    }

    /** Whether the profile says the service keeps scope vocabulary through an administration surface. */
    public static boolean keepsAnAdministrationSurface(GuardProfile profile) {
        return Boolean.parseBoolean(settings(profile).string("administrationSurface", "false"));
    }

    private static ProbeSettings settings(GuardProfile profile) {
        return ProbeSettings.of(profile, VerbSurfaceConformanceProbe.class.getSimpleName(), "administrationSurface",
            "verbSurface", "administrationDeclaration", "routeClasses", "minimumRoutes");
    }

    /** The routes of a declaration file, {@code METHOD path}; all rows where {@code classes} is null. */
    static Set<String> routes(Path file, List<String> classes) {
        if (!Files.isRegularFile(file)) {
            throw new IllegalStateException("the declaration file " + file.toAbsolutePath().normalize()
                + " does not exist; set settings.VerbSurfaceConformanceProbe to where the service keeps it");
        }
        List<String> header = null;
        Set<String> routes = new LinkedHashSet<>();
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                List<String> cells = Arrays.stream(line.split("\t")).map(String::strip).toList();
                if (header == null) {
                    header = cells;
                    if (!header.contains("method") || !header.contains("path")) {
                        throw new IllegalStateException(file + " has no columns method and path in its header " + header);
                    }
                    continue;
                }
                String method = cell(header, cells, "method");
                String path = cell(header, cells, "path");
                if (classes != null && !classes.contains(cell(header, cells, "class"))) {
                    continue;
                }
                if (!method.equals("-") && !path.equals("-") && !method.isEmpty() && !path.isEmpty()) {
                    routes.add(method + " " + path);
                }
            }
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
        return routes;
    }

    private static String cell(List<String> header, List<String> cells, String column) {
        int index = header.indexOf(column);
        return index < 0 || index >= cells.size() ? "" : cells.get(index);
    }

    /** Every JAX-RS route of the compiled classes, {@code METHOD path}, with the class that builds it. */
    static Map<String, String> builtRoutes(JavaClasses classes) {
        Map<String, String> routes = new TreeMap<>();
        for (JavaClass type : classes) {
            if (!type.isAnnotatedWith(PATH)) {
                continue;
            }
            Class<?> loaded = ServiceClasses.load(type);
            String onClass = pathOf(loaded.getAnnotations()).orElse("");
            for (Method method : loaded.getDeclaredMethods()) {
                Optional<String> verb = httpMethodOf(method);
                if (verb.isPresent()) {
                    routes.put(verb.get() + " " + normalise(onClass, pathOf(method.getAnnotations()).orElse("")),
                        type.getSimpleName() + "." + method.getName());
                }
            }
        }
        return routes;
    }

    private static Optional<String> pathOf(Annotation[] annotations) {
        return Arrays.stream(annotations).filter(a -> a.annotationType().getName().equals(PATH))
            .findFirst().map(VerbSurfaceConformanceProbe::value);
    }

    private static Optional<String> httpMethodOf(Method method) {
        for (Annotation annotation : method.getAnnotations()) {
            for (Annotation meta : annotation.annotationType().getAnnotations()) {
                if (meta.annotationType().getName().equals(HTTP_METHOD)) {
                    return Optional.of(value(meta));
                }
            }
        }
        return Optional.empty();
    }

    private static String value(Annotation annotation) {
        try {
            return String.valueOf(annotation.annotationType().getMethod("value").invoke(annotation));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("@" + annotation.annotationType().getName() + " has no value", e);
        }
    }

    /** Joins a class path and a method path, and writes a template parameter as its name. */
    static String normalise(String onClass, String onMethod) {
        String joined = (onClass + "/" + onMethod).replaceAll("/{2,}", "/");
        if (joined.length() > 1 && joined.endsWith("/")) {
            joined = joined.substring(0, joined.length() - 1);
        }
        if (!joined.startsWith("/")) {
            joined = "/" + joined;
        }
        return TEMPLATE.matcher(joined).replaceAll("{$1}");
    }

    private static String pathOf(String route) {
        return route.substring(route.indexOf(' ') + 1);
    }
}
