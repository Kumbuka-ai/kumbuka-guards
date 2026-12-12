/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.copies.tenancy;

import ai.kumbuka.guards.copies.Configurations;
import jakarta.ws.rs.container.ContainerRequestContext;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The request filter pins the resolved tenant for the request and unbinds it
 * after the response, and a failed unbind is a failure rather than a pooled
 * thread left with a foreign tenant; the configured resolver answers the
 * tenant the start check judged, and only that.
 */
class TenantRequestFilterTest {

    private static final UUID CONFIGURED = UUID.fromString("00000000-0000-0000-0000-0000000000cc");

    @Test
    void the_request_runs_under_the_resolved_tenant_and_the_response_unbinds_it() {
        ThreadLocalTenantContext context = new ThreadLocalTenantContext();
        context.resolver = () -> UUID.fromString("00000000-0000-0000-0000-0000000000ff");
        TenantRequestFilter filter = filter(context, () -> CONFIGURED);
        Map<String, Object> properties = new HashMap<>();
        ContainerRequestContext request = request(properties);

        filter.filter(request);
        assertThat(context.current()).isEqualTo(CONFIGURED);
        assertThat(properties).containsOnlyKeys(TenantRequestFilter.CONTEXT_HANDLE);

        filter.filter(request, null);
        assertThat(context.current()).as("the pooled thread carries nothing of the request after it")
            .isEqualTo(UUID.fromString("00000000-0000-0000-0000-0000000000ff"));
        assertThat(properties).isEmpty();
    }

    @Test
    void a_response_without_a_bound_request_unbinds_nothing() {
        ThreadLocalTenantContext context = new ThreadLocalTenantContext();
        context.resolver = () -> CONFIGURED;

        filter(context, () -> CONFIGURED).filter(request(new HashMap<>()), null);

        assertThat(context.current()).isEqualTo(CONFIGURED);
    }

    @Test
    void a_failed_unbind_is_a_failure_and_the_handle_is_dropped() throws Exception {
        ThreadLocalTenantContext context = new ThreadLocalTenantContext();
        context.resolver = () -> CONFIGURED;
        TenantRequestFilter filter = filter(context, () -> CONFIGURED);
        Map<String, Object> properties = new HashMap<>();
        ContainerRequestContext request = request(properties);
        filter.filter(request);
        AutoCloseable later = context.bind(UUID.randomUUID());

        assertThatThrownBy(() -> filter.filter(request, null))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("tenant unbind failed")
            .hasCauseInstanceOf(IllegalStateException.class)
            .rootCause().hasMessageContaining("out of order");
        assertThat(properties).isEmpty();
        later.close();
    }

    @Test
    void the_configured_resolver_answers_the_tenant_the_start_check_judged() {
        ConfiguredTenantResolver resolver = new ConfiguredTenantResolver(
            Configurations.of(TenancyConfigurationGuard.TENANT_KEY, CONFIGURED.toString()));

        assertThat(resolver.currentTenant()).isEqualTo(CONFIGURED);
        assertThatThrownBy(() -> new ConfiguredTenantResolver(Configurations.of()).currentTenant())
            .as("a resolver never guesses: an absent tenant is the start check's refusal")
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("'copies.tenant-id' is not set");
    }

    private static TenantRequestFilter filter(TenantContext context, TenantResolver resolver) {
        TenantRequestFilter filter = new TenantRequestFilter();
        filter.context = context;
        filter.resolver = resolver;
        return filter;
    }

    private static ContainerRequestContext request(Map<String, Object> properties) {
        return (ContainerRequestContext) Proxy.newProxyInstance(TenantRequestFilterTest.class.getClassLoader(),
            new Class<?>[] {ContainerRequestContext.class}, (proxy, method, args) -> switch (method.getName()) {
                case "setProperty" -> {
                    properties.put((String) args[0], args[1]);
                    yield null;
                }
                case "getProperty" -> properties.get((String) args[0]);
                case "removeProperty" -> {
                    properties.remove((String) args[0]);
                    yield null;
                }
                default -> throw new UnsupportedOperationException(method.getName());
            });
    }
}
