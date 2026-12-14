/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.texts;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.ProbeSettings;
import ai.kumbuka.guards.statics.SourceTree;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Every text that tells a caller what to do is phrased positively, as the act
 * to perform (C12.5; DEC-0043 R21).
 *
 * <h2>Over which texts</h2>
 *
 * The files of the instructing kinds of C12.2 that the service has: the
 * remedies ({@code remedy}), the next steps ({@code next}), the descriptions of
 * the tools, the arguments and the values ({@code tool}, {@code argument},
 * {@code value}), and the protocol messages ({@code protocol}). The messages of
 * the refusals and the notices state a finding and may state it in the
 * negative; they are not read here.
 *
 * <h2>What it refuses</h2>
 *
 * The words R21 lists, as whole words and in any case: not, never, no, none,
 * nothing, nobody, neither, nor, cannot, without, avoid, unless, refrain, the
 * contraction {@code n't} at the end of any word, and the phrase
 * {@code instead of} across any white space. It keeps no list of exceptions: a
 * text that needs one of these words is rewritten until it does not, so the
 * probe admits no declared departure.
 *
 * <h2>How many texts it reads</h2>
 *
 * More than the floor the service sets, {@code settings.floor} (required): the
 * contract has each service set it just below its own count, and no shared
 * number (C12.5). A bundle read empty or not found then fails rather than
 * passing as one with nothing to refuse. The directory of the bundle files is
 * {@code settings.MessageBundleProbe.messages}, as {@link MessageBundleProbe}
 * reads it.
 *
 * <h2>The closed module of an edition</h2>
 *
 * <strong>Conditional</strong> for the profile {@code edition}: the probe runs
 * where the closed module carries a {@code @MessageBundle} under its base
 * package, and then in full, the floor required as for a service. Where it
 * carries none, it addresses no text of its own to a caller, and the probe is
 * aborted with the reason before it reads a setting, so no floor is asked for
 * that would describe nothing. The condition is read off the code; no setting
 * turns it. Against a service and the router it always runs.
 */
@ExtendWith(GuardProfileExtension.class)
public final class PositivePhrasingLintProbe {

    /** The instructing kinds of C12.2, by the names of their files. */
    public static final List<String> INSTRUCTING = List.of("remedy", "next", "tool", "argument", "value", "protocol");

    private static final Pattern REFUSED = Pattern.compile(
        "\\b(not|never|no|none|nothing|nobody|neither|nor|cannot|without|avoid|unless|refrain)\\b|n't\\b"
            + "|\\binstead\\s+of\\b", Pattern.CASE_INSENSITIVE);

    @Test
    void every_instructing_text_states_the_act_to_perform(GuardProfile profile) {
        MessageBundles.assumeBundlesUnderEdition(profile, PositivePhrasingLintProbe.class, "C12.5");
        ProbeSettings settings = ProbeSettings.of(profile, PositivePhrasingLintProbe.class.getSimpleName(), "floor");
        int floor = Integer.parseInt(settings.required("floor", "C12.5 has each service set the floor of texts the "
            + "lint reads just below its own count"));
        String directory = ProbeSettings.of(profile, MessageBundleProbe.class.getSimpleName(), "messages")
            .string("messages", "messages");
        Path messages = SourceTree.of(profile).mainResources().resolve(directory);
        Findings findings = Findings.of(profile, PositivePhrasingLintProbe.class, "C12.5");
        int read = 0;
        for (String kind : INSTRUCTING) {
            Path file = messages.resolve(kind + ".properties");
            if (!Files.isRegularFile(file)) {
                continue;
            }
            Properties texts = SourceTree.properties(file);
            if (texts.isEmpty()) {
                findings.add(kind + ".properties", "holds no text; an empty file passes the lint unread");
            }
            read += texts.size();
            for (String key : texts.stringPropertyNames().stream().sorted().toList()) {
                refused(texts.getProperty(key)).forEach(word -> findings.add(kind + "." + key, "says '" + word
                    + "' in \"" + texts.getProperty(key) + "\""));
            }
        }
        if (read <= floor) {
            throw new AssertionError(PositivePhrasingLintProbe.class.getSimpleName() + " (C12.5) against "
                + profile.service() + ": read " + read + " instructing text(s) in " + messages + ", not more than the "
                + "floor of " + floor + "; a lint that reads too little passes for the wrong reason. Check the "
                + "directory, or set settings.PositivePhrasingLintProbe.floor just below the service's count");
        }
        findings.assertNoneAdmittingNoDeparture("every instructing text states the act to perform",
            "Rephrase the text as what to do, and a fact as what is there; a model carries out an instruction more "
                + "reliably than it inverts a prohibition (DEC-0043 R21).");
    }

    /** The refused words in one text, in lower case, in the order they stand. */
    static List<String> refused(String text) {
        List<String> found = new ArrayList<>();
        Matcher match = REFUSED.matcher(text);
        while (match.find()) {
            found.add(match.group().toLowerCase(Locale.ROOT).replaceAll("\\s+", " "));
        }
        return found;
    }
}
