/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The catalogue of the kit by the rules of the service contract, as the kit
 * carries it in {@code ai/kumbuka/guards/core/catalogue/rules.tsv}: per rule
 * its status, the probes that check it, the probes planned where the kit
 * lacks one, the profiles it binds and why.
 *
 * <p>Beside it, {@code kit-probes.tsv} names the probes that hold a rule of
 * the kit itself and no rule of the contract. {@link #violations} is what a test
 * of the kit holds the catalogue against: the probes the kit builds and the
 * manifests of the profiles.
 *
 * @param contract the revision and the file name of the contract the catalogue is written against
 * @param sections the sections of the catalogue, key to title, in order
 * @param rules    the rows, in order
 */
public record RuleCatalogue(String contract, Map<String, String> sections, List<Rule> rules) {

    /** The resource of the catalogue. */
    public static final String RESOURCE = "ai/kumbuka/guards/core/catalogue/rules.tsv";

    /** The resource of the probes without a rule of the contract. */
    public static final String KIT_PROBES_RESOURCE = "ai/kumbuka/guards/core/catalogue/kit-probes.tsv";

    /** The header of the catalogue. */
    public static final String HEADER = "rule\tguard\tstatus\tprobes\tplanned\tprofiles\tremark";

    /** The header of the probes without a rule of the contract. */
    public static final String KIT_PROBES_HEADER = "probe\tnode\treason";

    /** The section of the rows that are rules beyond the contract, for downstream composition builds. */
    public static final String NODES = "nodes";

    private static final Pattern CONTRACT_RULE = Pattern.compile("C([0-9]+)\\.[0-9]+(/[a-z]+(-[a-z]+)*)?");
    private static final Pattern NODE_RULE = Pattern.compile("composition/[a-z]+(-[a-z]+)*");
    private static final Pattern PROBE = Pattern.compile("[A-Z][A-Za-z0-9]*Probe");

    /** Where the kit stands on a rule. */
    public enum Status {

        /** One or more probes of the kit check the rule. */
        PROBED("probed"),

        /** The kit checks a part of the rule; the remark names the part it lacks. */
        PARTIAL("partial"),

        /** A probe could check the rule and the kit has none; the planned column names it. */
        TO_BUILD("to-build"),

        /** The rule is the service's to hold, in the service; the remark says why. */
        SERVICE("service"),

        /** A start-up check of the service holds the rule, observed by a probe of the kit or not. */
        START_CHECK("start-check"),

        /** The contract itself says no guard is buildable. */
        NONE_BUILDABLE("none-buildable"),

        /** The contract names a review criterion and no probe is planned: deciding it means reading or judging. */
        REVIEW("review");

        private final String spelling;

        Status(String spelling) {
            this.spelling = spelling;
        }

        /** The status as the catalogue writes it. */
        public String spelling() {
            return spelling;
        }

        static Optional<Status> of(String spelling) {
            return Arrays.stream(values()).filter(s -> s.spelling.equals(spelling)).findFirst();
        }
    }

    /**
     * One rule and where the kit stands on it.
     *
     * @param id       the rule: {@code C<section>.<n>}, {@code C<section>.<n>/<case>}, or {@code composition/<name>}
     * @param guard    the guard column of the contract, as it stands at the commit of the catalogue
     * @param status   where the kit stands
     * @param probes   the simple names of the probes of the kit that check it
     * @param planned  the simple names of the probes planned for what the kit lacks
     * @param profiles the profiles the rule binds
     * @param remark   why, and what is missing
     * @param line     the line of the row in its resource
     */
    public record Rule(String id, String guard, Status status, List<String> probes, List<String> planned,
            Set<ProfileKind> profiles, String remark, int line) {

        public Rule {
            probes = List.copyOf(probes);
            planned = List.copyOf(planned);
            profiles = profiles.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(profiles));
        }

        /** The section the rule belongs to: the number of a rule of the contract, {@value RuleCatalogue#NODES} otherwise. */
        public String section() {
            Matcher contract = CONTRACT_RULE.matcher(id);
            return contract.matches() ? contract.group(1) : NODES;
        }

        /** Whether the rule is a rule of the contract. */
        public boolean ofTheContract() {
            return CONTRACT_RULE.matcher(id).matches();
        }
    }

    /**
     * A probe without a rule of the contract.
     *
     * @param probe  the simple name of the probe
     * @param node   the rule of the kit it holds
     * @param reason why it is no row of the catalogue
     */
    public record KitProbe(String probe, String node, String reason) {
    }

    public RuleCatalogue {
        sections = Collections.unmodifiableMap(new LinkedHashMap<>(sections));
        rules = List.copyOf(rules);
    }

    /** The catalogue the kit carries. */
    public static RuleCatalogue load() {
        return from(KitTable.load(RESOURCE, HEADER));
    }

    /** The catalogue in {@code text}, refusing every malformed row. */
    public static RuleCatalogue parse(String text) {
        return from(KitTable.parse(RESOURCE, text, HEADER));
    }

    /** The probes without a rule of the contract, as the kit carries them. */
    public static List<KitProbe> kitProbes() {
        return kitProbes(KitTable.load(KIT_PROBES_RESOURCE, KIT_PROBES_HEADER));
    }

    /** The probes without a rule of the contract, in {@code text}. */
    public static List<KitProbe> parseKitProbes(String text) {
        return kitProbes(KitTable.parse(KIT_PROBES_RESOURCE, text, KIT_PROBES_HEADER));
    }

    /** The section keys in the order the catalogue declares them. */
    public List<String> sectionOrder() {
        return List.copyOf(sections.keySet());
    }

    /**
     * What keeps the catalogue from standing for the kit: a rule twice; a probe
     * named that the kit does not build; a built probe in no row and not in
     * the list of probes without a rule; a status whose columns contradict it
     * (probed or partial without a probe, a probe beside a status that has
     * none, to-build without a planned probe, a planned probe the kit already
     * builds, a remark missing where the status needs one); a probe none of
     * the row's profiles binds, and, for a probed rule, a profile that binds
     * none of its probes.
     *
     * @param catalogue the catalogue
     * @param kitProbes the probes without a rule of the contract
     * @param built     the simple names of the probes the kit builds
     * @param manifests the manifest of every profile
     */
    public static List<String> violations(RuleCatalogue catalogue, List<KitProbe> kitProbes, Collection<String> built,
            Map<ProfileKind, ProfileManifest> manifests) {
        List<String> violations = new ArrayList<>();
        Set<String> seen = new TreeSet<>();
        Set<String> named = new TreeSet<>();
        for (Rule rule : catalogue.rules()) {
            String at = rule.id() + " (line " + rule.line() + ")";
            if (!seen.add(rule.id())) {
                violations.add(at + " stands twice");
            }
            if (!catalogue.sections().containsKey(rule.section())) {
                violations.add(at + " belongs to section " + rule.section() + ", which the catalogue does not declare");
            }
            for (String probe : rule.probes()) {
                named.add(probe);
                if (!built.contains(probe)) {
                    violations.add(at + " names " + probe + ", which is no probe the kit builds");
                } else if (rule.profiles().stream().noneMatch(kind -> manifests.get(kind).binds(probe))) {
                    violations.add(at + " names " + probe + ", which none of its profiles " + names(rule.profiles())
                        + " binds");
                }
            }
            for (String planned : rule.planned()) {
                if (built.contains(planned)) {
                    violations.add(at + " plans " + planned + ", which the kit builds already; name it under probes");
                }
            }
            statusViolations(rule, at, manifests, violations);
        }
        for (KitProbe kitProbe : kitProbes) {
            if (!built.contains(kitProbe.probe())) {
                violations.add(kitProbe.probe() + " stands in kit-probes.tsv and is no probe the kit builds");
            }
            if (named.contains(kitProbe.probe())) {
                violations.add(kitProbe.probe() + " stands in kit-probes.tsv and in a row of the catalogue; it has a "
                    + "rule of the contract or it has none");
            }
        }
        new TreeSet<>(built).stream()
            .filter(probe -> !named.contains(probe) && kitProbes.stream().noneMatch(k -> k.probe().equals(probe)))
            .forEach(probe -> violations.add(probe + " is built and stands in no row of the catalogue; name it at "
                + "the rule it checks, or in kit-probes.tsv with the node it holds"));
        return violations;
    }

    private static void statusViolations(Rule rule, String at, Map<ProfileKind, ProfileManifest> manifests,
            List<String> violations) {
        switch (rule.status()) {
            case PROBED -> {
                if (rule.probes().isEmpty()) {
                    violations.add(at + " is probed and names no probe");
                }
                for (ProfileKind kind : rule.profiles()) {
                    if (!rule.probes().isEmpty() && rule.probes().stream().noneMatch(manifests.get(kind)::binds)) {
                        violations.add(at + " is probed for the profile " + kind.yamlName() + ", which binds none of "
                            + rule.probes() + "; the rule is partial");
                    }
                }
            }
            case PARTIAL -> {
                if (rule.probes().isEmpty()) {
                    violations.add(at + " is partial and names no probe; without one it is to-build");
                }
                if (rule.remark().isEmpty()) {
                    violations.add(at + " is partial and its remark names no missing part");
                }
            }
            case TO_BUILD -> {
                if (!rule.probes().isEmpty()) {
                    violations.add(at + " is to-build and names probes " + rule.probes() + "; it is partial");
                }
                if (rule.planned().isEmpty()) {
                    violations.add(at + " is to-build and plans no probe");
                }
            }
            case SERVICE, REVIEW, NONE_BUILDABLE -> {
                if (!rule.probes().isEmpty()) {
                    violations.add(at + " is " + rule.status().spelling() + " and names probes " + rule.probes());
                }
                if (rule.remark().isEmpty()) {
                    violations.add(at + " is " + rule.status().spelling() + " and its remark gives no reason");
                }
            }
            case START_CHECK -> {
                if (rule.remark().isEmpty()) {
                    violations.add(at + " is a start-check and its remark names no check");
                }
            }
        }
    }

    private static RuleCatalogue from(KitTable table) {
        String contract = null;
        Map<String, String> sections = new LinkedHashMap<>();
        for (List<String> statement : table.statements()) {
            switch (statement.get(0)) {
                case "contract" -> {
                    if (statement.size() != 3 || contract != null) {
                        throw new IllegalStateException(table.resource() + ": one @contract with the commit and the path");
                    }
                    contract = statement.get(1) + " " + statement.get(2);
                }
                case "section" -> {
                    if (statement.size() != 3 || sections.put(statement.get(1), statement.get(2)) != null) {
                        throw new IllegalStateException(table.resource() + ": @section " + statement
                            + " is not one key and its title, once");
                    }
                }
                default -> throw new IllegalStateException(table.resource() + ": @" + statement.get(0)
                    + " is no statement of the catalogue; write @contract or @section");
            }
        }
        if (contract == null) {
            throw new IllegalStateException(table.resource() + " names no @contract it is written against");
        }
        List<Rule> rules = new ArrayList<>();
        for (KitTable.Row row : table.rows()) {
            String where = table.resource() + " line " + row.line();
            String id = row.cell(0);
            if (!CONTRACT_RULE.matcher(id).matches() && !NODE_RULE.matcher(id).matches()) {
                throw new IllegalStateException(where + ": '" + id + "' is no rule; write C<section>.<n>, "
                    + "C<section>.<n>/<case> or composition/<name>");
            }
            Status status = Status.of(row.cell(2)).orElseThrow(() -> new IllegalStateException(where + ": '"
                + row.cell(2) + "' is no status; write one of " + Arrays.stream(Status.values())
                .map(Status::spelling).collect(Collectors.joining(", "))));
            List<String> probes = names(where, "probes", row.cell(3));
            List<String> planned = names(where, "planned", row.cell(4));
            Set<ProfileKind> profiles = EnumSet.noneOf(ProfileKind.class);
            for (String name : KitTable.list(row.cell(5))) {
                profiles.add(ProfileKind.fromYamlName(name).orElseThrow(() -> new IllegalStateException(where
                    + ": '" + name + "' is no profile")));
            }
            if (profiles.isEmpty()) {
                throw new IllegalStateException(where + ": " + id + " binds no profile");
            }
            rules.add(new Rule(id, row.cell(1), status, probes, planned, profiles, row.cell(6), row.line()));
        }
        return new RuleCatalogue(contract, sections, rules);
    }

    private static List<String> names(String where, String column, String cell) {
        List<String> names = KitTable.list(cell);
        for (String name : names) {
            if (!PROBE.matcher(name).matches()) {
                throw new IllegalStateException(where + ": '" + name + "' in " + column
                    + " is no simple class name ending in Probe");
            }
        }
        return names;
    }

    private static List<KitProbe> kitProbes(KitTable table) {
        List<KitProbe> probes = new ArrayList<>();
        for (KitTable.Row row : table.rows()) {
            String where = table.resource() + " line " + row.line();
            if (!PROBE.matcher(row.cell(0)).matches() || row.cell(1).isEmpty() || row.cell(2).isEmpty()) {
                throw new IllegalStateException(where + " is not <Probe>\\t<node>\\t<reason>");
            }
            probes.add(new KitProbe(row.cell(0), row.cell(1), row.cell(2)));
        }
        return List.copyOf(probes);
    }

    private static String names(Set<ProfileKind> profiles) {
        return profiles.stream().map(ProfileKind::yamlName).sorted().collect(Collectors.joining(", "));
    }
}
