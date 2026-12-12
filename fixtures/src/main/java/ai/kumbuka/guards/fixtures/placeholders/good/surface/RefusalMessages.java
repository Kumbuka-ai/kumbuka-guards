/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtures.placeholders.good.surface;

import io.quarkus.qute.i18n.Message;
import io.quarkus.qute.i18n.MessageBundle;

import java.util.List;

/** The sound case: every placeholder is a type the declaration builds. */
@MessageBundle("refusal")
public interface RefusalMessages {

    @Message
    String argumentMissing(List<ArgumentName> names, VerbName verb);
}
