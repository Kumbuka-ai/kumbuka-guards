/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.bundles.bad.surface;

import io.quarkus.qute.i18n.Message;
import io.quarkus.qute.i18n.MessageBundle;

/** THE PLANTED DEFECT: a text written in Java, and a file that lacks a text. */
@MessageBundle("refusal")
public interface RefusalMessages {

    @Message("The scope is locked for writes.")
    String scopeLocked();

    @Message
    String notFound();
}
