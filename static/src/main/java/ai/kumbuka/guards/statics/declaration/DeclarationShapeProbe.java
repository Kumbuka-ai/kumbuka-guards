/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.statics.declaration;

import ai.kumbuka.guards.core.GuardProfile;
import ai.kumbuka.guards.core.GuardProfileExtension;
import ai.kumbuka.guards.statics.Findings;
import ai.kumbuka.guards.statics.SourceTree;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The declaration the service builds has the shape of the contract (C5.3,
 * C5.4, C5.5, C5.8).
 *
 * <p>Reads the declaration the build writes -- by default
 * {@code target/declaration.json}, the file every service's declaration test
 * writes from the running application and attaches to its release -- and
 * checks it with {@link DeclarationShape}. The declaration carries the texts of
 * the message bundles, which exist only in the running application, so the
 * file exists once the integration tests have run: a service runs the probes of
 * this package after them (README, "How a service uses it"). A missing file
 * fails loud, naming the path.
 *
 * <p>Settings: the path is {@code settings.SourceTree.declaration}. The shape is
 * one for every service (C5.5), so this probe admits no declared departure.
 */
@ExtendWith(GuardProfileExtension.class)
public final class DeclarationShapeProbe {

    @Test
    void the_declaration_has_the_shape_of_the_contract(GuardProfile profile) {
        Path file = declarationOf(profile, DeclarationShapeProbe.class);
        Findings findings = Findings.of(profile, DeclarationShapeProbe.class, "C5.3, C5.4, C5.5, C5.8");
        for (String violation : DeclarationShape.violations(DeclarationShape.read(file))) {
            int colon = violation.indexOf(": ");
            findings.add(violation.substring(0, colon), violation.substring(colon + 2));
        }
        findings.assertNoneAdmittingNoDeparture("the declaration " + file + " has the one shape every service "
                + "declares in",
            "Build the declaration as C5.3 to C5.5 and C5.8 write it: the members they name and no others, "
                + "each with a value, shape_version \"3\".");
    }

    /** The declaration file of the profile; a missing one fails loud. */
    static Path declarationOf(GuardProfile profile, Class<?> probe) {
        Path file = SourceTree.of(profile).declaration();
        if (!Files.isRegularFile(file)) {
            throw new AssertionError(probe.getSimpleName() + " against " + profile.service() + ": no declaration at "
                + file.toAbsolutePath().normalize() + ". The probe reads the declaration the build writes from the "
                + "running application; run it after the test that writes the file, or set "
                + "settings.SourceTree.declaration to where the build writes it");
        }
        return file;
    }
}
