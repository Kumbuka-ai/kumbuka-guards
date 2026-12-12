/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.layers;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.GuardedClasses;
import ai.kumbuka.guards.statics.SourceTree;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The dependency direction between the packages is acyclic, with the single
 * named exception of {@code domain} and {@code repository}; {@code tenancy}
 * depends on no package of its own service; and the verb surface depends on no
 * adapter (C2.2, with C1.1).
 *
 * <p>Read from the compiled production classes: every dependency a class has
 * on a class of another package under the base package is an edge between the
 * two packages, whether it comes from an import, a fully qualified name, a
 * signature or an annotation. A cycle is any strongly connected set of
 * packages, of any length; the one the contract names -- {@code domain} and
 * {@code repository} on their own -- is admitted, and a longer cycle through
 * them is not.
 *
 * <p>Departures are declared by the target as listed: a cycle as its packages
 * in order, joined by {@code " <-> "}; an edge as {@code from -> to}.
 */
@ExtendWith(GuardProfileExtension.class)
public final class PackageDirectionProbe {

    /** The one cycle C2.2 admits. */
    public static final Set<String> ENTITY_COUPLING = Set.of("domain", "repository");

    @Test
    void the_package_graph_points_one_way(GuardProfile profile) {
        Map<String, Map<String, String>> graph = graph(profile);
        Findings findings = Findings.of(profile, PackageDirectionProbe.class, "C2.2");
        graph.forEach((from, edges) -> edges.forEach((to, example) -> {
            if (from.equals("tenancy") || from.startsWith("tenancy.")) {
                findings.add(from + " -> " + to, "tenancy depends on its own service: " + example);
            }
            if ((from.equals("surface") || from.startsWith("surface.")) && (to.equals("adapter") || to.startsWith("adapter."))) {
                findings.add(from + " -> " + to, "the verb surface depends on an adapter: " + example);
            }
        }));
        for (List<String> cycle : cycles(graph)) {
            if (Set.copyOf(cycle).equals(ENTITY_COUPLING)) {
                continue;
            }
            StringBuilder detail = new StringBuilder("the packages depend on each other in a cycle:");
            for (String from : cycle) {
                graph.getOrDefault(from, Map.of()).forEach((to, example) -> {
                    if (cycle.contains(to)) {
                        detail.append(' ').append(from).append(" -> ").append(to).append(" (").append(example).append(");");
                    }
                });
            }
            findings.add(String.join(" <-> ", cycle), detail.toString());
        }
        findings.assertNone("the dependencies between the packages point one way, tenancy depends on no package of "
                + "its service, and the verb surface on no adapter",
            "Give the surface its own input types and let the adapter translate; keep tenancy free of the service; "
                + "break a cycle by moving the class that closes it into the layer it belongs to.");
    }

    /** From package to package, relative to the base package, each edge with one dependency that makes it. */
    static Map<String, Map<String, String>> graph(GuardProfile profile) {
        Map<String, Map<String, String>> graph = new TreeMap<>();
        String base = profile.basePackage();
        for (JavaClass type : GuardedClasses.of(profile)) {
            String from = SourceTree.layerOf(base, type.getPackageName());
            if (from.isEmpty() || from.equals(type.getPackageName())) {
                continue;
            }
            for (Dependency dependency : type.getDirectDependenciesFromSelf()) {
                String targetPackage = dependency.getTargetClass().getPackageName();
                if (!targetPackage.equals(base) && !targetPackage.startsWith(base + ".")) {
                    continue;
                }
                String to = SourceTree.layerOf(base, targetPackage);
                if (to.isEmpty() || to.equals(from)) {
                    continue;
                }
                graph.computeIfAbsent(from, k -> new TreeMap<>()).putIfAbsent(to,
                    type.getSimpleName() + " uses " + dependency.getTargetClass().getSimpleName());
            }
        }
        return graph;
    }

    /** Every strongly connected set of more than one package, each sorted, by Tarjan's algorithm. */
    static List<List<String>> cycles(Map<String, Map<String, String>> graph) {
        Set<String> nodes = new TreeSet<>(graph.keySet());
        graph.values().forEach(edges -> nodes.addAll(edges.keySet()));
        Map<String, Integer> index = new HashMap<>();
        Map<String, Integer> low = new HashMap<>();
        Deque<String> stack = new ArrayDeque<>();
        Set<String> onStack = new HashSet<>();
        List<List<String>> found = new ArrayList<>();
        int[] counter = {0};
        for (String node : nodes) {
            if (!index.containsKey(node)) {
                connect(node, graph, index, low, stack, onStack, found, counter);
            }
        }
        return found;
    }

    private static void connect(String node, Map<String, Map<String, String>> graph, Map<String, Integer> index,
                                Map<String, Integer> low, Deque<String> stack, Set<String> onStack,
                                List<List<String>> found, int[] counter) {
        index.put(node, counter[0]);
        low.put(node, counter[0]);
        counter[0]++;
        stack.push(node);
        onStack.add(node);
        for (String next : graph.getOrDefault(node, Map.of()).keySet()) {
            if (!index.containsKey(next)) {
                connect(next, graph, index, low, stack, onStack, found, counter);
                low.put(node, Math.min(low.get(node), low.get(next)));
            } else if (onStack.contains(next)) {
                low.put(node, Math.min(low.get(node), index.get(next)));
            }
        }
        if (low.get(node).equals(index.get(node))) {
            List<String> component = new ArrayList<>();
            String member;
            do {
                member = stack.pop();
                onStack.remove(member);
                component.add(member);
            } while (!member.equals(node));
            if (component.size() > 1) {
                found.add(component.stream().sorted().toList());
            }
        }
    }
}
