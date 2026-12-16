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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Renders the generated part of CATALOGUE.md from the catalogue by the rules
 * of the contract, the probes without a rule of the contract and the
 * manifests of the profiles: the summary per status, one table per section
 * of the contract, the probes without a rule, and the manifest of each
 * profile. The data stays the one source; the document follows it.
 */
final class CatalogueDocument {

    /** The line that opens the generated part. */
    static final String BEGIN = "<!-- generated:catalogue -- rendered by CatalogueDocumentTest from rules.tsv, "
        + "kit-probes.tsv and the manifests of the profiles; edit those, not this part -->";

    /** The line that closes the generated part. */
    static final String END = "<!-- /generated:catalogue -->";

    private static final Map<RuleCatalogue.Status, String> MEANING = Map.of(
        RuleCatalogue.Status.PROBED, "One or more probes of the kit check the rule.",
        RuleCatalogue.Status.PARTIAL, "The kit checks a part of the rule; the remark names the part it lacks.",
        RuleCatalogue.Status.TO_BUILD, "A probe could check the rule and the kit has none; Planned names it.",
        RuleCatalogue.Status.SERVICE, "The rule stays with the service; the remark says why.",
        RuleCatalogue.Status.START_CHECK, "A start-up check of the service holds the rule, observed by a probe of the "
            + "kit where one is named.",
        RuleCatalogue.Status.NONE_BUILDABLE, "The contract itself says no guard is buildable.",
        RuleCatalogue.Status.REVIEW, "The contract names a review criterion and no probe is planned: deciding it "
            + "means reading prose or judging a design.");

    private CatalogueDocument() {
    }

    /** The generated part, from {@link #BEGIN} to {@link #END}, each line ended. */
    static String render(RuleCatalogue catalogue, List<RuleCatalogue.KitProbe> kitProbes,
            Map<ProfileKind, ProfileManifest> manifests) {
        StringBuilder out = new StringBuilder(BEGIN).append("\n\n");
        summary(out, catalogue);
        out.append("## The rules, by section of the contract\n\n");
        for (String key : catalogue.sectionOrder()) {
            List<RuleCatalogue.Rule> rules = catalogue.rules().stream().filter(r -> r.section().equals(key)).toList();
            out.append("### ").append(key.equals(RuleCatalogue.NODES) ? "" : key + ". ")
                .append(catalogue.sections().get(key)).append("\n\n");
            out.append("| Rule | Status | Probes of the kit | Planned | Profiles | Guard in the contract | Remark |\n");
            out.append("|---|---|---|---|---|---|---|\n");
            for (RuleCatalogue.Rule rule : rules) {
                out.append("| ").append(rule.id())
                    .append(" | `").append(rule.status().spelling()).append('`')
                    .append(" | ").append(code(rule.probes()))
                    .append(" | ").append(code(rule.planned()))
                    .append(" | ").append(profiles(rule))
                    .append(" | ").append(text(rule.guard()))
                    .append(" | ").append(text(rule.remark()))
                    .append(" |\n");
            }
            out.append('\n');
        }
        planned(out, catalogue);
        out.append("## Probes without a rule of the contract\n\n");
        out.append("| Probe of the kit | Rule of the kit | Why it is no row above |\n|---|---|---|\n");
        for (RuleCatalogue.KitProbe kitProbe : kitProbes) {
            out.append("| `").append(kitProbe.probe()).append("` | ").append(kitProbe.node()).append(" | ")
                .append(text(kitProbe.reason())).append(" |\n");
        }
        out.append('\n');
        out.append("## The profiles\n\n");
        out.append("Each profile binds the probes of its manifest, ")
            .append("`core/src/main/resources/ai/kumbuka/guards/core/profiles/<profile>.tsv`, and no other. ")
            .append("A probe the profile does not bind is skipped with its reason; a conditional probe runs where its ")
            .append("condition holds and is skipped with its reason otherwise. Neither is ever reported as passed.\n\n");
        for (ProfileKind kind : ProfileKind.values()) {
            ProfileManifest manifest = manifests.get(kind);
            out.append("### `").append(kind.yamlName()).append("`: ").append(manifest.bindings().size())
                .append(" probes\n\n");
            out.append("| Probe of the profile | Binding | Condition |\n|---|---|---|\n");
            for (ProfileManifest.Binding binding : manifest.bindings()) {
                out.append("| `").append(binding.probe()).append("` | ")
                    .append(binding.conditional() ? "conditional" : "every").append(" | ")
                    .append(binding.condition().isEmpty() ? "" : text(binding.condition())).append(" |\n");
            }
            out.append('\n');
        }
        return out.append(END).append('\n').toString();
    }

    private static void summary(StringBuilder out, RuleCatalogue catalogue) {
        out.append("## Summary\n\n");
        String[] against = catalogue.contract().split(" ");
        out.append("Written against the platform service contract, `").append(against[1]).append("` at revision `")
            .append(against[0])
            .append("`.\n\n");
        out.append("| Status | Rules of the contract | Rules beyond the contract | What it means |\n|---|---|---|---|\n");
        long contractTotal = 0;
        long nodeTotal = 0;
        for (RuleCatalogue.Status status : RuleCatalogue.Status.values()) {
            long contract = catalogue.rules().stream().filter(r -> r.status() == status && r.ofTheContract()).count();
            long nodes = catalogue.rules().stream().filter(r -> r.status() == status && !r.ofTheContract()).count();
            contractTotal += contract;
            nodeTotal += nodes;
            out.append("| `").append(status.spelling()).append("` | ").append(contract).append(" | ").append(nodes)
                .append(" | ").append(MEANING.get(status)).append(" |\n");
        }
        out.append("| total | ").append(contractTotal).append(" | ").append(nodeTotal).append(" | |\n\n");
    }

    /** The list of the kit's planned probes: each with the rules it is planned for, in the order of the catalogue. */
    private static void planned(StringBuilder out, RuleCatalogue catalogue) {
        Map<String, List<String>> planned = new LinkedHashMap<>();
        for (RuleCatalogue.Rule rule : catalogue.rules()) {
            rule.planned().forEach(name -> planned.computeIfAbsent(name, n -> new ArrayList<>()).add(rule.id()));
        }
        out.append("## Planned probes\n\n");
        out.append("The probes the kit lacks, each with the rules it is planned for. None of them is built yet.\n\n");
        out.append("| Planned probe | For the rules |\n|---|---|\n");
        planned.forEach((name, rules) -> out.append("| `").append(name).append("` | ")
            .append(String.join(", ", rules)).append(" |\n"));
        out.append('\n');
    }

    private static String code(List<String> names) {
        return names.stream().map(n -> "`" + n + "`").collect(Collectors.joining(", "));
    }

    private static String profiles(RuleCatalogue.Rule rule) {
        return Arrays.stream(ProfileKind.values()).filter(rule.profiles()::contains).map(ProfileKind::yamlName)
            .collect(Collectors.joining(", "));
    }

    /** A cell of the data as Markdown: angle brackets and asterisks are text, not markup. */
    private static String text(String cell) {
        return cell.replace("<", "&lt;").replace(">", "&gt;").replace("*", "\\*");
    }
}
