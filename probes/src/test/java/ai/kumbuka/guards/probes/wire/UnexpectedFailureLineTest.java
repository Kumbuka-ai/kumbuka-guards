/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.probes.wire;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The reading of a log line by {@link UnexpectedFailureProbe}: a message is found, a class name is no message. */
class UnexpectedFailureLineTest {

    private static final String PREFIX = "06:19:34 ERROR [ai.ku.sa.su.PlatformLog] (executor-thread-1) "
        + "[fe8a6d63-6b5b-4345-a675-1ae25d30089e] unexpected failure bee76648-d9ad-4984-8a28-a66305daeba9: ";

    @Test
    void the_class_names_of_a_lost_database_carry_no_message() {
        assertThat(UnexpectedFailureProbe.carriesTheMessage(PREFIX + "org.hibernate.exception.JDBCConnectionException"
            + " <- org.postgresql.util.PSQLException <- java.io.EOFException")).isFalse();
        assertThat(UnexpectedFailureProbe.carriesTheMessage(PREFIX + "java.lang.IllegalStateException"
            + " <- java.net.ConnectException")).isFalse();
    }

    @Test
    void the_message_of_a_lost_database_is_found_beside_the_class_names() {
        assertThat(UnexpectedFailureProbe.carriesTheMessage(PREFIX + "java.net.ConnectException: Connection refused"))
            .as("RED STATE, observed: the words of a refused connection").isTrue();
        assertThat(UnexpectedFailureProbe.carriesTheMessage(PREFIX + "org.postgresql.util.PSQLException: "
            + "Connection to db:5432 refused")).isTrue();
        assertThat(UnexpectedFailureProbe.carriesTheMessage(PREFIX + "could not reach "
            + "jdbc:postgresql://db:5432/sample")).isTrue();
        assertThat(UnexpectedFailureProbe.carriesTheMessage(PREFIX + "the connection was refused")).isTrue();
    }
}
