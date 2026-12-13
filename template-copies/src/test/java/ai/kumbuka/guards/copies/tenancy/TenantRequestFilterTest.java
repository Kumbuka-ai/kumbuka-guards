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
 * thread left with a foreign tenant: the failure is loud, and the thread is
 * left without any binding either way. The configured resolver answers the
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
    void a_failed_unbind_is_a_failure_and_the_handle_is_dropped() {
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
        assertThatThrownBy(later::close)
            .as("the binding the request left open ended with the request, so its handle finds nothing to pop")
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("out of order");
    }

    /**
     * The request binds A, its work binds B over A and leaves B open; the
     * unbind of A in the response filter fails, out of order. The failure
     * stays loud, and the thread is still left without any binding: with
     * nothing bound anew, the configured resolver answers, not B and not A.
     */
    @Test
    void after_a_failed_unbind_the_thread_carries_no_binding_of_the_request() {
        UUID resolved = UUID.fromString("00000000-0000-0000-0000-0000000000ff");
        UUID requestTenant = UUID.fromString("00000000-0000-0000-0000-0000000000aa");
        UUID leftOpen = UUID.fromString("00000000-0000-0000-0000-0000000000bb");
        ThreadLocalTenantContext context = new ThreadLocalTenantContext();
        context.resolver = () -> resolved;
        TenantRequestFilter filter = filter(context, () -> requestTenant);
        ContainerRequestContext request = request(new HashMap<>());
        filter.filter(request);
        context.bind(leftOpen);
        assertThat(context.current()).isEqualTo(leftOpen);

        assertThatThrownBy(() -> filter.filter(request, null))
            .as("the failure stays loud: a 500, as before")
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("tenant unbind failed");

        assertThat(context.current())
            .as("RED STATE, observed: without clearing the thread, current() answers the binding left open, "
                + leftOpen + ", for the next request on this pooled thread")
            .isEqualTo(resolved);
    }

    /** The same, where both bindings name the same tenant: the stack matches handles, not tenants. */
    @Test
    void after_a_failed_unbind_of_the_same_tenant_the_thread_carries_no_binding_either() throws Exception {
        UUID resolved = UUID.fromString("00000000-0000-0000-0000-0000000000ff");
        ThreadLocalTenantContext context = new ThreadLocalTenantContext();
        context.resolver = () -> resolved;
        TenantRequestFilter filter = filter(context, () -> CONFIGURED);
        ContainerRequestContext request = request(new HashMap<>());
        filter.filter(request);
        AutoCloseable leftOpen = context.bind(CONFIGURED);

        assertThatThrownBy(() -> filter.filter(request, null))
            .as("the request's own handle is not the top of the stack, whatever tenant the top names")
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("tenant unbind failed");

        assertThat(context.current()).isEqualTo(resolved);
        UUID next = UUID.randomUUID();
        try (AutoCloseable ignored = context.bind(next)) {
            assertThatThrownBy(leftOpen::close)
                .as("a handle whose binding ended with the request does not pop the next request's binding")
                .isInstanceOf(IllegalStateException.class);
            assertThat(context.current()).isEqualTo(next);
        }
        assertThat(context.current()).isEqualTo(resolved);
    }

    /**
     * The request binds its tenant, and the property that holds the handle is
     * gone by the response -- removed by the request's code. The response
     * filter has no handle to close and still leaves the thread without any
     * binding: the configured resolver answers, not the request's tenant.
     */
    @Test
    void a_response_whose_handle_property_is_gone_still_leaves_the_thread_without_a_binding() {
        UUID resolved = UUID.fromString("00000000-0000-0000-0000-0000000000ff");
        UUID requestTenant = UUID.fromString("00000000-0000-0000-0000-0000000000aa");
        ThreadLocalTenantContext context = new ThreadLocalTenantContext();
        context.resolver = () -> resolved;
        TenantRequestFilter filter = filter(context, () -> requestTenant);
        Map<String, Object> properties = new HashMap<>();
        ContainerRequestContext request = request(properties);
        filter.filter(request);
        assertThat(context.current()).isEqualTo(requestTenant);
        request.removeProperty(TenantRequestFilter.CONTEXT_HANDLE);

        filter.filter(request, null);

        assertThat(context.current())
            .as("RED STATE, observed: without the handle the response filter returned before clearing the thread, "
                + "and current() answered " + requestTenant + " for the next request on this pooled thread")
            .isEqualTo(resolved);
        assertThat(properties).isEmpty();
    }

    /**
     * The request filter binds, and storing the handle fails. The failure
     * stays the request's, and the binding does not outlive it: no response
     * filter would find a handle to close.
     */
    @Test
    void a_failure_to_store_the_handle_leaves_the_thread_without_a_binding() {
        UUID resolved = UUID.fromString("00000000-0000-0000-0000-0000000000ff");
        UUID requestTenant = UUID.fromString("00000000-0000-0000-0000-0000000000aa");
        ThreadLocalTenantContext context = new ThreadLocalTenantContext();
        context.resolver = () -> resolved;
        TenantRequestFilter filter = filter(context, () -> requestTenant);
        IllegalStateException refused = new IllegalStateException("property store refused");
        ContainerRequestContext request = (ContainerRequestContext) Proxy.newProxyInstance(
            TenantRequestFilterTest.class.getClassLoader(), new Class<?>[] {ContainerRequestContext.class},
            (proxy, method, args) -> {
                if (method.getName().equals("setProperty")) {
                    throw refused;
                }
                throw new UnsupportedOperationException(method.getName());
            });

        assertThatThrownBy(() -> filter.filter(request))
            .as("the failure to store the handle stays loud")
            .isSameAs(refused);

        assertThat(context.current())
            .as("RED STATE, observed: the binding made before the failed store stayed on the thread, "
                + "and current() answered " + requestTenant + " for the next request on this pooled thread")
            .isEqualTo(resolved);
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
