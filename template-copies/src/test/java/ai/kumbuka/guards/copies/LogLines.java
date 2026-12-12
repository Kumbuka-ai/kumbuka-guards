/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.copies;

import java.text.MessageFormat;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/**
 * The log lines one class writes while an action runs, read through
 * java.util.logging, which JBoss Logging writes to in this module's tests
 * ({@code org.jboss.logging.provider=jdk}).
 */
public final class LogLines {

    private LogLines() {
    }

    /** The lines {@code writer} logged while {@code action} ran; a refusal of the action is its own. */
    public static List<LogRecord> of(Class<?> writer, Runnable action) {
        List<LogRecord> records = new CopyOnWriteArrayList<>();
        Handler capture = new Handler() {
            @Override
            public void publish(LogRecord logged) {
                records.add(logged);
            }

            @Override
            public void flush() {
                // nothing buffered
            }

            @Override
            public void close() {
                // nothing held
            }
        };
        Logger logger = Logger.getLogger(writer.getName());
        logger.addHandler(capture);
        try {
            action.run();
        } catch (RuntimeException refused) {
            // the refusal is the action's; the records are the answer
        } finally {
            logger.removeHandler(capture);
        }
        return List.copyOf(records);
    }

    /** The text of a line as the format prints it. */
    public static String text(LogRecord line) {
        Object[] parameters = line.getParameters();
        return parameters == null || parameters.length == 0 ? line.getMessage()
            : MessageFormat.format(line.getMessage(), parameters);
    }
}
