/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * The probes a profile binds: the one source of truth for which probe runs
 * against which kind of repository.
 *
 * <p>Each profile has its manifest, the resource
 * {@code ai/kumbuka/guards/core/profiles/<profile>.tsv}: one row per probe it
 * binds, written as the catalogue writes it ({@code time.ClockUsageProbe}),
 * with its binding -- {@code every} where it runs against every repository of
 * the profile, {@code conditional} where it runs only where the condition
 * holds -- and the condition. A probe of {@code every} may name a condition
 * for one of its tests. A probe no profile binds stands, with its reason, in
 * {@code unbound.tsv}.
 *
 * <p>{@link GuardProfileExtension} skips a probe the profile of the run does
 * not bind, with that reason: it is reported as skipped, never as passed. A
 * test of the kit holds the manifests closed against the probes the kit builds
 * ({@link #violations}).
 *
 * @param profile  the profile the manifest belongs to
 * @param bindings the probes it binds, in the order of the manifest
 */
public record ProfileManifest(ProfileKind profile, List<Binding> bindings) {

    /** The header of every manifest. */
    public static final String HEADER = "probe\tbinding\tcondition";

    /** The header of the list of probes no profile binds. */
    public static final String UNBOUND_HEADER = "probe\treason";

    /** The resource of the list of probes no profile binds. */
    public static final String UNBOUND_RESOURCE = "ai/kumbuka/guards/core/profiles/unbound.tsv";

    private static final Pattern PROBE = Pattern.compile("[a-z]+\\.[A-Z][A-Za-z0-9]*Probe");

    /**
     * One probe a profile binds.
     *
     * @param probe       the probe as the catalogue writes it, {@code <package>.<Name>}
     * @param conditional whether it runs only where its condition holds
     * @param condition   the condition, empty for a probe of {@code every} that names none
     */
    public record Binding(String probe, boolean conditional, String condition) {

        /** The simple class name of the probe. */
        public String simpleName() {
            return ProfileManifest.simpleName(probe);
        }

        /** The fully qualified class name of the probe. */
        public String className() {
            return ProfileManifest.className(probe);
        }
    }

    /**
     * A probe that no profile binds.
     *
     * @param probe  the probe as the catalogue writes it
     * @param reason why no profile binds it
     */
    public record Unbound(String probe, String reason) {
    }

    public ProfileManifest {
        bindings = List.copyOf(bindings);
    }

    /** The resource of the manifest of {@code profile}. */
    public static String resource(ProfileKind profile) {
        return "ai/kumbuka/guards/core/profiles/" + profile.yamlName() + ".tsv";
    }

    /** The manifest of {@code profile} the kit carries. */
    public static ProfileManifest of(ProfileKind profile) {
        return from(profile, KitTable.load(resource(profile), HEADER));
    }

    /** The manifests of every profile the kit carries. */
    public static Map<ProfileKind, ProfileManifest> all() {
        Map<ProfileKind, ProfileManifest> manifests = new EnumMap<>(ProfileKind.class);
        for (ProfileKind kind : ProfileKind.values()) {
            manifests.put(kind, of(kind));
        }
        return manifests;
    }

    /** The manifest of {@code profile} in {@code text}, refusing every malformed row. */
    public static ProfileManifest parse(ProfileKind profile, String text) {
        return from(profile, KitTable.parse(resource(profile), text, HEADER));
    }

    /** The probes no profile binds, as the kit carries them. */
    public static List<Unbound> unbound() {
        return unbound(KitTable.load(UNBOUND_RESOURCE, UNBOUND_HEADER));
    }

    /** The probes no profile binds, in {@code text}. */
    public static List<Unbound> parseUnbound(String text) {
        return unbound(KitTable.parse(UNBOUND_RESOURCE, text, UNBOUND_HEADER));
    }

    /** The binding of the probe of the simple name {@code simpleName}, where this profile binds it. */
    public Optional<Binding> binding(String simpleName) {
        return bindings.stream().filter(b -> b.simpleName().equals(simpleName)).findFirst();
    }

    /** Whether this profile binds the probe of the simple name {@code simpleName}. */
    public boolean binds(String simpleName) {
        return binding(simpleName).isPresent();
    }

    /** The simple class name of a probe written {@code <package>.<Name>}. */
    public static String simpleName(String probe) {
        return probe.substring(probe.indexOf('.') + 1);
    }

    /** The fully qualified class name of a probe written {@code <package>.<Name>}: the black-box probes in their artefact, the others in static. */
    public static String className(String probe) {
        return (probe.startsWith("wire.") || probe.startsWith("isolation.")
            ? "ai.kumbuka.guards.probes." : "ai.kumbuka.guards.statics.") + probe;
    }

    /**
     * What keeps the manifests from being closed against the probes the kit
     * builds: a probe a manifest or the unbound list names that the kit does
     * not build, a built probe no manifest binds and the unbound list does not
     * name, and a probe the unbound list names that a manifest binds.
     *
     * @param manifests the manifest of every profile
     * @param unbound   the probes no profile binds
     * @param built     the probes the kit builds, written {@code <package>.<Name>}
     */
    public static List<String> violations(Map<ProfileKind, ProfileManifest> manifests, List<Unbound> unbound,
            Collection<String> built) {
        List<String> violations = new ArrayList<>();
        Set<String> bound = new TreeSet<>();
        manifests.forEach((kind, manifest) -> manifest.bindings().forEach(binding -> {
            bound.add(binding.probe());
            if (!built.contains(binding.probe())) {
                violations.add(binding.probe() + " stands in the manifest of the profile " + kind.yamlName()
                    + " and is no probe the kit builds");
            }
        }));
        for (Unbound entry : unbound) {
            if (!built.contains(entry.probe())) {
                violations.add(entry.probe() + " stands in the list of unbound probes and is no probe the kit builds");
            }
            if (bound.contains(entry.probe())) {
                violations.add(entry.probe() + " stands in the list of unbound probes and is bound by a profile");
            }
        }
        new TreeSet<>(built).stream()
            .filter(probe -> !bound.contains(probe) && unbound.stream().noneMatch(u -> u.probe().equals(probe)))
            .forEach(probe -> violations.add(probe + " is built and bound by no profile; bind it in a manifest, or "
                + "list it in unbound.tsv with the reason no profile binds it"));
        return violations;
    }

    private static ProfileManifest from(ProfileKind profile, KitTable table) {
        if (!table.statements().isEmpty()) {
            throw new IllegalStateException(table.resource() + " carries a statement; a manifest carries rows alone");
        }
        List<Binding> bindings = new ArrayList<>();
        for (KitTable.Row row : table.rows()) {
            String probe = row.cell(0);
            String where = table.resource() + " line " + row.line();
            if (!PROBE.matcher(probe).matches()) {
                throw new IllegalStateException(where + ": '" + probe + "' is not written <package>.<Name>Probe");
            }
            boolean conditional = switch (row.cell(1)) {
                case "every" -> false;
                case "conditional" -> true;
                default -> throw new IllegalStateException(where + ": '" + row.cell(1)
                    + "' is no binding; write every or conditional");
            };
            if (conditional && row.cell(2).isEmpty()) {
                throw new IllegalStateException(where + ": the conditional binding of " + probe + " names no condition");
            }
            if (bindings.stream().anyMatch(b -> b.simpleName().equals(simpleName(probe)))) {
                throw new IllegalStateException(where + ": " + probe + " is bound twice");
            }
            bindings.add(new Binding(probe, conditional, row.cell(2)));
        }
        return new ProfileManifest(profile, bindings);
    }

    private static List<Unbound> unbound(KitTable table) {
        List<Unbound> unbound = new ArrayList<>();
        for (KitTable.Row row : table.rows()) {
            String where = table.resource() + " line " + row.line();
            if (!PROBE.matcher(row.cell(0)).matches()) {
                throw new IllegalStateException(where + ": '" + row.cell(0) + "' is not written <package>.<Name>Probe");
            }
            if (row.cell(1).isEmpty()) {
                throw new IllegalStateException(where + ": " + row.cell(0) + " is unbound without a reason");
            }
            unbound.add(new Unbound(row.cell(0), row.cell(1)));
        }
        return List.copyOf(unbound);
    }
}
