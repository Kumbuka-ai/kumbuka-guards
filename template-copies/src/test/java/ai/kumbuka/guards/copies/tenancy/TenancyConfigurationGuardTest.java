/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.copies.tenancy;

import ai.kumbuka.guards.copies.Configurations;
import ai.kumbuka.guards.copies.LogLines;
import io.quarkus.runtime.StartupEvent;
import jakarta.annotation.Priority;
import jakarta.enterprise.event.Observes;
import jakarta.interceptor.Interceptor;
import org.eclipse.microprofile.config.Config;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.LogRecord;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The start check of the tenancy template refuses every way a deployment
 * leaves its tenant out, names the key and the variable, writes the refusal on
 * a line of its own, and answers a configured tenant (C19.1, C19.2).
 *
 * <p>The cases of the three services' tests of their start checks, merged:
 * {@code TenancyConfigurationGuardTest} of memory, {@code TenantConfigurationGuardTest}
 * of worklist and the refusal cases of {@code TenancyConfigurationRefusalTest}
 * of dispatch (CATALOGUE.md names each case's origin). What those tests held
 * of the shipped configuration file of their service is the probe
 * {@code configuration.TenancyConfigurationGuardProbe}; the scope key of
 * dispatch is dispatch's own and stays with it. Run against the copy the sync
 * tool writes for the service {@code copies}: key {@code copies.tenant-id},
 * variable {@code COPIES_TENANT_ID}.
 */
class TenancyConfigurationGuardTest {

    private static final String KEY = TenancyConfigurationGuard.TENANT_KEY;
    private static final String A_UUID = "00000000-0000-0000-0000-000000000001";

    @Test
    void the_key_and_the_variable_are_derived_from_the_one_named_site() {
        assertThat(TenancyConfigurationGuard.SERVICE)
            .as("the sync tool wrote the service name of the profile into the named site")
            .isEqualTo("copies");
        assertThat(KEY).isEqualTo("copies.tenant-id");
        assertThat(TenancyConfigurationGuard.TENANT_VARIABLE).isEqualTo("COPIES_TENANT_ID");
    }

    /** memory: a configuration with no tenant refuses the start and names the key. */
    @Test
    void a_configuration_with_no_tenant_refuses_the_start_and_names_the_key_and_the_variable() {
        assertThatThrownBy(() -> TenancyConfigurationGuard.requireConfigured(Configurations.of()))
            .as("RED STATE, observed: a configuration with no tenant must refuse the start")
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("'" + KEY + "' is not set")
            .as("and the message names the environment variable a deployment sets")
            .hasMessageContaining("COPIES_TENANT_ID");
    }

    /**
     * dispatch: the shipped file alone, with no environment behind it, does not
     * start the service. Its value is a reference to an absent variable, which
     * the configuration cannot resolve; that arrives as the absent key it is.
     */
    @Test
    void the_shipped_configuration_alone_does_not_start_the_service() {
        assertThatThrownBy(() -> TenancyConfigurationGuard.requireConfigured(Configurations.shipped()))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("'" + KEY + "' is not set")
            .hasMessageContaining("COPIES_TENANT_ID")
            .as("the four ways of leaving the setting out arrive as one message naming the key, not in the "
                + "wording of the expansion machinery")
            .hasMessageNotContaining("SRCFG");
    }

    /**
     * dispatch: the configuration under test expands references at all. A
     * configuration that did not would answer the raw reference, the guard
     * would refuse it as no uuid, and every case here would pass whether or
     * not the value was absent.
     */
    @Test
    void the_configuration_under_test_expands_references_at_all() {
        Config config = Configurations.shipped(KEY, A_UUID);

        assertThat(config.getValue("copies.tenant-reference", String.class)).isEqualTo(A_UUID);
        assertThat(TenancyConfigurationGuard.requireConfigured(config)).isEqualTo(UUID.fromString(A_UUID));
    }

    /** dispatch: the refusal stands in a log line of its own, WARN, naming the problem, without the exception. */
    @Test
    void the_refusal_stands_in_a_log_line_of_its_own() {
        List<LogRecord> lines = LogLines.of(TenancyLog.class, () ->
            TenancyConfigurationGuard.requireConfigured(Configurations.shipped()));

        assertThat(lines)
            .as("RED STATE, observed with the guard only throwing: no line said why the start was refused, and "
                + "the format prints no exception")
            .singleElement()
            .satisfies(line -> {
                assertThat(line.getLevel().intValue()).as("WARN, a configuration anomaly")
                    .isEqualTo(Level.WARNING.intValue());
                assertThat(LogLines.text(line)).isEqualTo("start refused: " + TenancyLog.StartProblem.TENANT_NOT_SET);
                assertThat(line.getThrown()).as("the line carries no exception").isNull();
            });
    }

    /** memory, dispatch, worklist: an empty value is not a set one, and is named empty rather than absent. */
    @Test
    void an_empty_value_is_not_a_set_one() {
        assertThatThrownBy(() -> TenancyConfigurationGuard.requireConfigured(Configurations.of(KEY, "")))
            .isInstanceOf(IllegalStateException.class)
            .as("an exported-but-empty environment variable is the ordinary shape of a misconfigured deployment, "
                + "and it arrives as a present key with a blank value rather than as an absent one")
            .hasMessageContaining("'" + KEY + "' is empty")
            .hasMessageContaining("COPIES_TENANT_ID");
        assertThat(LogLines.of(TenancyLog.class, () ->
                TenancyConfigurationGuard.requireConfigured(Configurations.of(KEY, ""))))
            .extracting(LogLines::text).containsExactly("start refused: " + TenancyLog.StartProblem.TENANT_EMPTY);
    }

    /** dispatch, worklist: a blank value is not a set value either. */
    @Test
    void a_blank_value_is_not_a_set_one_either() {
        assertThatThrownBy(() -> TenancyConfigurationGuard.requireConfigured(Configurations.of(KEY, "   ")))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("'" + KEY + "' is empty");
    }

    /**
     * memory, dispatch, worklist: a value that is not a uuid is refused where
     * it is set, not where it is used. Unlike worklist's check, the message
     * does not repeat the value: a configuration value is no text for a
     * message, and neither the line nor the exception carries it.
     */
    @Test
    void a_value_that_is_not_a_uuid_is_refused_here_rather_than_at_the_session_binding() {
        assertThatThrownBy(() -> TenancyConfigurationGuard.requireConfigured(Configurations.of(KEY, "the-alpha-estate")))
            .isInstanceOf(IllegalStateException.class)
            .as("a value of another shape would otherwise reach the session binding and fail there, in a message "
                + "about a cast rather than about this setting")
            .hasMessageContaining("'" + KEY + "' is set to something that is not a uuid")
            .hasMessageContaining("COPIES_TENANT_ID")
            .hasMessageNotContaining("the-alpha-estate");
        assertThat(LogLines.of(TenancyLog.class, () ->
                TenancyConfigurationGuard.requireConfigured(Configurations.of(KEY, "the-alpha-estate"))))
            .extracting(LogLines::text)
            .containsExactly("start refused: " + TenancyLog.StartProblem.TENANT_NOT_A_UUID);
    }

    /**
     * worklist: the sentinel that stood in for an unset variable is refused.
     * C19.2 admits no sentinel in the shipped file (the probe holds that); a
     * sentinel that arrives anyway is no uuid, and is refused as one.
     */
    @Test
    void a_sentinel_standing_in_for_an_unset_variable_is_refused() {
        assertThatThrownBy(() -> TenancyConfigurationGuard.requireConfigured(
                Configurations.of(KEY, "COPIES_TENANT_ID_UNSET")))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining(KEY)
            .hasMessageContaining("COPIES_TENANT_ID");
    }

    /**
     * memory, dispatch, worklist: a configured tenant is answered. The other
     * half: without it every refusal above would hold just as well against a
     * guard that refuses everything.
     */
    @Test
    void a_configured_tenant_is_answered() {
        UUID tenant = UUID.randomUUID();

        assertThat(TenancyConfigurationGuard.requireConfigured(Configurations.of(KEY, tenant.toString())))
            .isEqualTo(tenant);
    }

    /** worklist: a value with whitespace around it is the same tenant. */
    @Test
    void a_configured_tenant_with_whitespace_around_it_is_the_same_tenant() {
        assertThat(TenancyConfigurationGuard.requireConfigured(Configurations.of(KEY, "  " + A_UUID + "  ")))
            .isEqualTo(UUID.fromString(A_UUID));
    }

    /**
     * worklist: the guard observes the startup event, read off the method
     * rather than assumed, and at the platform's priority, before the
     * service's own observers.
     */
    @Test
    void the_guard_runs_on_the_startup_event_before_the_services_own_observers() throws Exception {
        Method observer = TenancyConfigurationGuard.class
            .getDeclaredMethod("refuseToStartWithoutTheAxis", StartupEvent.class);
        Parameter event = observer.getParameters()[0];

        assertThat(event.getAnnotation(Observes.class))
            .as("without @Observes this class is a bean nothing ever calls, and the service would start on a "
                + "tenant it refused")
            .isNotNull();
        assertThat(event.getAnnotation(Priority.class)).isNotNull()
            .extracting(Priority::value).isEqualTo(Interceptor.Priority.PLATFORM_BEFORE);
    }

    /**
     * worklist: the observer applies the same condition, to the configuration
     * the application runs with, and lets a configured tenant through.
     */
    @Test
    void the_observer_refuses_the_unusable_value_it_is_given() {
        TenancyConfigurationGuard guard = new TenancyConfigurationGuard();

        Configurations.ambient(Configurations.of(KEY, "COPIES_TENANT_ID_UNSET"), () ->
            assertThatThrownBy(() -> guard.refuseToStartWithoutTheAxis(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(KEY));
        Configurations.ambient(Configurations.of(KEY, A_UUID), () ->
            assertThatCode(() -> guard.refuseToStartWithoutTheAxis(null))
                .as("and it lets a configured tenant through, which keeps the assertion above about the value")
                .doesNotThrowAnyException());
    }
}
