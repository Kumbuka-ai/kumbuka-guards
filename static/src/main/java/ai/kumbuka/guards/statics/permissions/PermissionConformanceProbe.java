/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.permissions;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.GuardedClasses;
import ai.kumbuka.guards.statics.ProbeSettings;
import ai.kumbuka.guards.statics.ServiceClasses;
import com.tngtech.archunit.core.domain.JavaClasses;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Every call checks the one permission the platform's permission catalogue
 * gives it, before its body runs, and the community edition's role source
 * grants each role exactly the permissions of its row (ADR-0053, DEC-0052,
 * DEC-0054; the contract's rule "permission before object rules" under C8.7).
 *
 * <p><strong>The gates.</strong> The classes every call passes through and
 * that declare its permission -- the domain facades of one service, the door
 * class of another, the class of declared calls of a third -- are named in the
 * profile under {@code gates}. Held against the rows of {@code catalogue},
 * written from the platform's permission catalogue into the profile and never
 * read from the code:
 *
 * <ol>
 *   <li>every public method of a gate carries {@code @PermissionsAllowed}
 *       ({@code io.quarkus.security.PermissionsAllowed}) with exactly one
 *       permission, and has a row; a value written {@code name:action} names
 *       the permission {@code name};</li>
 *   <li>that permission is the permission of its row, and a permission of
 *       this service ({@code <service>.}...);</li>
 *   <li>it is checked against the scope the call addresses: the annotation
 *       names the binding's {@code ScopePermission} and the method's scope
 *       parameter ({@code scopeParameter});</li>
 *   <li>every row has its method.</li>
 * </ol>
 *
 * <p><strong>The role source</strong>, where the profile names one under
 * {@code roleSource}: a class of the service with the static methods
 * {@code mapped()}, the roles it maps, and {@code permissionsOf(Collection)},
 * the permissions a set of roles grants. Held against {@code roles}: every
 * role of the table grants exactly its row, every role of
 * {@code rolesWithoutPermission} grants none, and the source maps no role
 * beyond the table. Where the profile names no role source, this half does
 * not run and the report says so: it is aborted with the reason, reported as
 * skipped, never as passed.
 *
 * <p>Settings: {@code gates} (required; classes relative to the base package),
 * {@code catalogue} (required; {@code Gate.method=permission, ...}, the gate
 * by its simple name), {@code scopeParameter} (default {@code scope}),
 * {@code roleSource}, {@code roles} ({@code role=permission permission; ...}),
 * {@code rolesWithoutPermission}. Departures are declared per offence, as the
 * message lists its target: {@code Gate.method}, {@code Gate.method scope}.
 * The role table is the catalogue's and admits none.
 */
@ExtendWith(GuardProfileExtension.class)
public final class PermissionConformanceProbe {

    static final String PERMISSIONS_ALLOWED = "io.quarkus.security.PermissionsAllowed";
    static final String SCOPE_PERMISSION = "ScopePermission";

    @Test
    void every_gate_checks_the_permission_of_its_row(GuardProfile profile) {
        ProbeSettings settings = settings(profile);
        String why = "the probe holds the gates of the calls against the permission catalogue";
        List<String> gates = settings.list("gates", List.of());
        if (gates.isEmpty()) {
            settings.required("gates", why);
        }
        Map<String, String> catalogue = pairs(settings.required("catalogue", why), "catalogue");
        String scope = settings.string("scopeParameter", "scope");
        JavaClasses classes = GuardedClasses.of(profile);
        Findings findings = Findings.of(profile, PermissionConformanceProbe.class, "ADR-0053, DEC-0052");
        Set<String> answered = new TreeSet<>();
        for (String gate : gates) {
            String name = profile.basePackage() + "." + gate;
            Class<?> type = ServiceClasses.find(classes, name).orElse(null);
            if (type == null) {
                findings.add(gate, "is absent; the profile names it as a gate of the calls");
                continue;
            }
            Map<String, List<Method>> methods = new TreeMap<>();
            for (Method method : type.getDeclaredMethods()) {
                if (Modifier.isPublic(method.getModifiers()) && !Modifier.isStatic(method.getModifiers())
                        && !method.isSynthetic() && !method.isBridge()) {
                    methods.computeIfAbsent(method.getName(), m -> new ArrayList<>()).add(method);
                }
            }
            methods.forEach((method, overloads) -> {
                String target = type.getSimpleName() + "." + method;
                answered.add(target);
                for (Method overload : overloads) {
                    check(profile, target, overload, catalogue.get(target), scope, findings);
                }
            });
        }
        catalogue.keySet().stream().filter(row -> !answered.contains(row))
            .forEach(row -> findings.add(row, "has a row in the catalogue and no public method of a gate"));
        findings.assertNone("every public method of a gate checks the one permission of its row, a permission of "
                + profile.service() + ", against the scope it addresses, and every row has its method",
            "Declare @PermissionsAllowed with the permission of the row and ScopePermission over the scope "
                + "parameter, or give the method its row through the change to the permission catalogue.");
    }

    @Test
    void the_role_source_grants_each_role_the_permissions_of_its_row(GuardProfile profile) {
        ProbeSettings settings = settings(profile);
        String source = settings.optional("roleSource").orElse(null);
        Assumptions.assumeTrue(source != null, () -> "not run against " + profile.service() + ": the profile names "
            + "no role source (settings.PermissionConformanceProbe.roleSource), so the role half is not judged");
        Map<String, Set<String>> roles = new TreeMap<>();
        for (Map.Entry<String, String> row : pairsSplitBy(settings.required("roles", "a role source is held "
                + "against the roles of the permission catalogue"), ";", "roles").entrySet()) {
            roles.put(row.getKey(), new TreeSet<>(Arrays.asList(row.getValue().strip().split("\\s+"))));
        }
        Class<?> type = ServiceClasses.find(GuardedClasses.of(profile), profile.basePackage() + "." + source)
            .orElseThrow(() -> new AssertionError(PermissionConformanceProbe.class.getSimpleName() + " against "
                + profile.service() + ": no class " + source + " under the base package; set "
                + "settings.PermissionConformanceProbe.roleSource to the class that maps the roles"));
        List<String> offences = new ArrayList<>();
        roles.forEach((role, row) -> {
            Set<String> granted = grants(type, List.of(role));
            if (!granted.equals(row)) {
                offences.add(role + ": grants " + granted + "; the catalogue's row is " + row);
            }
        });
        for (String role : settings.list("rolesWithoutPermission", List.of())) {
            Set<String> granted = grants(type, List.of(role));
            if (!granted.isEmpty()) {
                offences.add(role + ": grants " + granted + "; the catalogue grants it no permission of "
                    + profile.service());
            }
        }
        for (String role : new TreeSet<>(strings(invoke(type, "mapped")))) {
            if (!roles.containsKey(role)) {
                offences.add(role + ": is mapped and is no row of the catalogue");
            }
        }
        if (!offences.isEmpty()) {
            throw new AssertionError(PermissionConformanceProbe.class.getSimpleName() + " (ADR-0053, DEC-0052) "
                + "against " + profile.service() + ": the role source " + source + " maps the roles of the catalogue "
                + "to the permissions of their rows, and nothing else\n  - " + String.join("\n  - ", offences)
                + "\nChange the permission catalogue first, then the profile's table and the role source together; "
                + "the role table is the catalogue's, so it admits no declared departure.");
        }
    }

    private static void check(GuardProfile profile, String target, Method method, String row, String scope,
                              Findings findings) {
        Annotation allowed = Arrays.stream(method.getAnnotations())
            .filter(a -> a.annotationType().getName().equals(PERMISSIONS_ALLOWED)).findFirst().orElse(null);
        if (allowed == null) {
            findings.add(target, "is a public method of a gate without @PermissionsAllowed");
            return;
        }
        List<String> checked = Arrays.stream((String[]) element(allowed, "value"))
            .map(PermissionConformanceProbe::nameOf).toList();
        if (checked.size() != 1) {
            findings.add(target, "checks " + checked + "; a call checks exactly one permission");
        } else if (row == null) {
            findings.add(target, "checks " + checked + " and has no row in the catalogue");
        } else if (!checked.get(0).equals(row)) {
            findings.add(target, "checks " + checked + "; its row names " + row);
        }
        if (checked.size() == 1 && !checked.get(0).startsWith(profile.service() + ".")) {
            findings.add(target, "checks " + checked.get(0) + ", which is no permission of " + profile.service());
        }
        Class<?> permission = (Class<?>) element(allowed, "permission");
        List<String> params = Arrays.asList((String[]) element(allowed, "params"));
        if (!permission.getSimpleName().equals(SCOPE_PERMISSION) || !params.contains(scope)) {
            findings.add(target + " scope", "checks its permission as " + permission.getSimpleName() + " over "
                + params + ", not as " + SCOPE_PERMISSION + " over the scope parameter " + scope);
        }
    }

    /** The permission a value of {@code @PermissionsAllowed} names: the part before its action, {@code name:action}. */
    static String nameOf(String value) {
        int colon = value.indexOf(':');
        return colon < 0 ? value : value.substring(0, colon);
    }

    private static ProbeSettings settings(GuardProfile profile) {
        return ProbeSettings.of(profile, PermissionConformanceProbe.class.getSimpleName(), "gates", "catalogue",
            "scopeParameter", "roleSource", "roles", "rolesWithoutPermission");
    }

    private static Object element(Annotation annotation, String name) {
        try {
            return annotation.annotationType().getMethod(name).invoke(annotation);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("@" + annotation.annotationType().getName() + " has no element " + name, e);
        }
    }

    private static Set<String> grants(Class<?> source, Collection<String> roles) {
        try {
            Method method = source.getDeclaredMethod("permissionsOf", Collection.class);
            method.setAccessible(true);
            return new TreeSet<>(strings(method.invoke(null, roles)));
        } catch (ReflectiveOperationException | LinkageError e) {
            throw new AssertionError(source.getName() + " has no static permissionsOf(Collection) the probe can "
                + "call: " + e, e);
        }
    }

    private static Object invoke(Class<?> source, String name) {
        try {
            Method method = source.getDeclaredMethod(name);
            method.setAccessible(true);
            return method.invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            throw new AssertionError(source.getName() + " has no static " + name + "() the probe can call: " + e, e);
        }
    }

    private static List<String> strings(Object answer) {
        if (!(answer instanceof Collection<?> values)) {
            throw new AssertionError("the role source answers no collection of names: " + answer);
        }
        return values.stream().map(String::valueOf).toList();
    }

    private static Map<String, String> pairs(String value, String key) {
        return pairsSplitBy(value, ",", key);
    }

    private static Map<String, String> pairsSplitBy(String value, String separator, String key) {
        Map<String, String> pairs = new LinkedHashMap<>();
        for (String entry : value.split(separator)) {
            if (entry.isBlank()) {
                continue;
            }
            int equals = entry.indexOf('=');
            if (equals < 0) {
                throw new IllegalStateException("settings.PermissionConformanceProbe." + key + " holds '"
                    + entry.strip() + "'; write each entry as name=value");
            }
            pairs.put(entry.substring(0, equals).strip(), entry.substring(equals + 1).strip());
        }
        return pairs;
    }
}
