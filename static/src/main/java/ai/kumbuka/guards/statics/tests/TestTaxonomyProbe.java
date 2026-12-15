/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.tests;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.GuardedTestClasses;
import ai.kumbuka.guards.statics.ProbeSettings;
import ai.kumbuka.guards.statics.ServiceClasses;
import com.tngtech.archunit.core.domain.JavaAnnotation;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMember;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * Three kinds of test, told apart by the suffix of the class name (C22.1 to
 * C22.3).
 *
 * <ul>
 *   <li>{@code *Test}: one class or a few plain classes, no container, no CDI,
 *       no Mockito (C22.1).</li>
 *   <li>{@code *ModuleTest}: a component against mocked interfaces with
 *       Mockito, no container (C22.2).</li>
 *   <li>{@code *IT}: against the real database (C22.3): a {@code @QuarkusTest}
 *       or {@code @QuarkusMainTest} with a test resource that starts the
 *       database, or a test that starts the database itself -- a class it
 *       constructs or starts that starts the database, or a
 *       {@code PostgreSQLContainer} of its own.</li>
 * </ul>
 *
 * <p>A class starts the database where it creates a
 * {@code PostgreSQLContainer}, or where it calls {@code start} or a
 * constructor of a class that starts the database, through as many classes
 * as the chain has: a test resource that starts a stack that creates the
 * container starts the database. Both kinds of *IT are judged against the same
 * set of such classes.
 *
 * <p>Every class of the test tree that holds a test method carries one of the
 * three suffixes. The suffix decides which plugin runs a class and how long the
 * build waits for it, so a {@code *Test} that boots the service is a slow test
 * in the fast lane, and a mock in a {@code *Test} is a component test claiming
 * to test one class.
 *
 * <p>Read from the compiled test classes under the base package
 * ({@link GuardedTestClasses}), a class with its nested and anonymous classes
 * as one. The annotations are recognised by their simple names
 * ({@code Test}, {@code ParameterizedTest}, {@code RepeatedTest},
 * {@code TestFactory}, {@code TestTemplate}; {@code QuarkusTest},
 * {@code QuarkusMainTest}, {@code QuarkusIntegrationTest},
 * {@code QuarkusTestResource}, {@code WithTestResource}, {@code TestProfile};
 * {@code Inject}), Mockito by its package {@code org.mockito}.
 *
 * <p>Settings: {@code minimumTestClasses}, the fewest classes with tests the
 * probe must find; default 1. Departures are declared per test class, by its
 * fully qualified name.
 */
@ExtendWith(GuardProfileExtension.class)
public final class TestTaxonomyProbe {

    static final Set<String> TEST_METHODS = Set.of("Test", "ParameterizedTest", "RepeatedTest", "TestFactory",
        "TestTemplate");
    static final Set<String> CONTAINERS = Set.of("QuarkusTest", "QuarkusMainTest", "QuarkusIntegrationTest",
        "QuarkusTestResource", "WithTestResource", "TestProfile");
    static final Set<String> SERVICE = Set.of("QuarkusTest", "QuarkusMainTest");
    static final Set<String> RESOURCES = Set.of("QuarkusTestResource", "WithTestResource");
    static final String DATABASE = "PostgreSQLContainer";

    @Test
    void every_test_class_keeps_to_the_kind_its_name_says(GuardProfile profile) {
        int minimum = ProbeSettings.of(profile, TestTaxonomyProbe.class.getSimpleName(), "minimumTestClasses")
            .integer("minimumTestClasses", 1);
        Map<String, List<JavaClass>> groups = new TreeMap<>();
        for (JavaClass type : GuardedTestClasses.of(profile)) {
            groups.computeIfAbsent(ServiceClasses.topLevelOf(type.getName()), k -> new ArrayList<>()).add(type);
        }
        Set<String> starters = starters(groups);

        Findings findings = Findings.of(profile, TestTaxonomyProbe.class, "C22.1, C22.2, C22.3");
        int tests = 0;
        for (Map.Entry<String, List<JavaClass>> group : groups.entrySet()) {
            List<JavaClass> members = group.getValue();
            if (members.stream().flatMap(m -> m.getMethods().stream()).noneMatch(m -> annotated(m, TEST_METHODS))) {
                continue;
            }
            tests++;
            String name = group.getKey();
            String simple = name.substring(name.lastIndexOf('.') + 1);
            boolean container = members.stream().anyMatch(m -> annotated(m, CONTAINERS));
            if (simple.endsWith("IT")) {
                if (members.stream().anyMatch(m -> annotated(m, SERVICE))) {
                    if (!hasDatabaseResource(members, starters)) {
                        findings.add(name, "boots the service with no test resource that starts the database; an *IT "
                            + "runs against the real database (C22.3)");
                    }
                } else if (!starters.contains(name)) {
                    findings.add(name, "is no @QuarkusTest and starts no database; an *IT runs against the real "
                        + "database (C22.3)");
                }
            } else if (simple.endsWith("ModuleTest")) {
                if (container) {
                    findings.add(name, "boots the service; a *ModuleTest has no container (C22.2)");
                }
            } else if (simple.endsWith("Test")) {
                if (members.stream().flatMap(m -> m.getDirectDependenciesFromSelf().stream())
                        .anyMatch(d -> d.getTargetClass().getPackageName().startsWith("org.mockito"))) {
                    findings.add(name, "uses Mockito; a *Test is plain (C22.1)");
                }
                if (container) {
                    findings.add(name, "boots the service; a *Test is plain (C22.1)");
                }
                if (members.stream().anyMatch(TestTaxonomyProbe::injects)) {
                    findings.add(name, "injects; a *Test is plain (C22.1)");
                }
            } else {
                findings.add(name, "holds tests and is none of *Test, *ModuleTest, *IT");
            }
        }
        if (tests < minimum) {
            throw new AssertionError(TestTaxonomyProbe.class.getSimpleName() + " against " + profile.service()
                + ": found " + tests + " test class(es) under " + profile.basePackage() + ", fewer than the " + minimum
                + " it reads at least; set settings.TestTaxonomyProbe.minimumTestClasses to the service's count");
        }
        findings.assertNone("every test class keeps to the kind its suffix names",
            "Rename a class that boots the service to *IT and give it the database, one that mocks to *ModuleTest, "
                + "or take the container and the mocks out of it.");
    }

    private static boolean annotated(JavaClass type, Set<String> names) {
        return annotationsOf(type).stream().anyMatch(a -> names.contains(a.getRawType().getSimpleName()));
    }

    /** The annotations of a class, those a repeated annotation's container holds among them. */
    private static List<JavaAnnotation<?>> annotationsOf(JavaClass type) {
        List<JavaAnnotation<?>> all = new ArrayList<>();
        for (JavaAnnotation<JavaClass> annotation : type.getAnnotations()) {
            all.add(annotation);
            if (annotation.get("value").orElse(null) instanceof Object[] values) {
                for (Object value : values) {
                    if (value instanceof JavaAnnotation<?> repeated) {
                        all.add(repeated);
                    }
                }
            }
        }
        return all;
    }

    private static boolean annotated(JavaMember member, Set<String> names) {
        return member.getAnnotations().stream().anyMatch(a -> names.contains(a.getRawType().getSimpleName()));
    }

    private static boolean injects(JavaClass type) {
        Stream<JavaMember> members = Stream.concat(Stream.concat(type.getFields().stream(),
            type.getMethods().stream()), type.getConstructors().stream());
        return members.anyMatch(m -> annotated(m, Set.of("Inject")))
            || type.getCodeUnits().stream().flatMap(unit -> unit.getParameters().stream())
                .anyMatch(p -> p.getAnnotations().stream().anyMatch(a -> a.getRawType().getSimpleName().equals("Inject")));
    }

    private static boolean hasDatabaseResource(List<JavaClass> members, Set<String> starters) {
        for (JavaClass member : members) {
            for (JavaAnnotation<?> annotation : annotationsOf(member)) {
                if (RESOURCES.contains(annotation.getRawType().getSimpleName())
                        && annotation.get("value").orElse(null) instanceof JavaClass resource
                        && starters.contains(ServiceClasses.topLevelOf(resource.getName()))) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * The classes that start the database, by top-level name: those that create
     * a {@code PostgreSQLContainer}, and every class that calls {@code start}
     * or a constructor of one of them, until no class is added.
     */
    private static Set<String> starters(Map<String, List<JavaClass>> groups) {
        Set<String> starters = new TreeSet<>();
        groups.forEach((name, members) -> {
            if (members.stream().flatMap(m -> m.getConstructorCallsFromSelf().stream())
                    .anyMatch(call -> call.getTargetOwner().getSimpleName().equals(DATABASE))) {
                starters.add(name);
            }
        });
        boolean grown = true;
        while (grown) {
            grown = false;
            for (Map.Entry<String, List<JavaClass>> group : groups.entrySet()) {
                if (!starters.contains(group.getKey()) && startsOneOf(group.getValue(), starters)) {
                    starters.add(group.getKey());
                    grown = true;
                }
            }
        }
        return starters;
    }

    private static boolean startsOneOf(List<JavaClass> members, Set<String> starters) {
        return members.stream().flatMap(m -> Stream.concat(m.getMethodCallsFromSelf().stream(),
                m.getConstructorCallsFromSelf().stream()))
            .anyMatch(call -> starters.contains(ServiceClasses.topLevelOf(call.getTargetOwner().getName()))
                && (call.getName().equals("start") || call.getName().equals("<init>")));
    }
}
