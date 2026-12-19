/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.copies.tenancy;

import ai.kumbuka.guards.copies.Configurations;
import jakarta.ws.rs.NotAuthorizedException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.core.EntityTag;
import jakarta.ws.rs.core.GenericType;
import jakarta.ws.rs.core.Link;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.core.NewCookie;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;

import java.lang.annotation.Annotation;
import java.lang.reflect.Proxy;
import java.net.URI;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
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

    /**
     * The resolver fails technically, its database stopped. The request
     * filter does not fail the request at the HTTP boundary: it binds nothing,
     * and the first access to the tenant on the adapter's path fails with the
     * resolver's own failure, where the adapter answers it as unexpected
     * (C8.3). After the response the thread carries no binding.
     */
    @Test
    void a_technical_failure_of_the_resolver_binds_nothing_and_surfaces_at_the_first_access() {
        IllegalStateException stopped = new IllegalStateException("database stopped");
        TenantResolver failing = () -> {
            throw stopped;
        };
        ThreadLocalTenantContext context = new ThreadLocalTenantContext();
        context.resolver = failing;
        TenantRequestFilter filter = filter(context, failing);
        Map<String, Object> properties = new HashMap<>();
        ContainerRequestContext request = request(properties);

        assertThatCode(() -> filter.filter(request))
            .as("RED STATE, observed: the request filter threw the resolver's failure, "
                + "and the MCP adapter's catch-all was never reached")
            .doesNotThrowAnyException();
        assertThat(properties).as("no handle is stored where nothing is bound").isEmpty();
        assertThatThrownBy(context::current)
            .as("the first access asks the resolver again and fails with its failure")
            .isSameAs(stopped);

        filter.filter(request, null);
        assertThat(properties).isEmpty();
        assertThatThrownBy(context::current)
            .as("after the response the thread carries no binding")
            .isSameAs(stopped);
    }

    /**
     * The resolver fails technically in the request filter and answers a
     * tenant when it is asked again. The filter binds nothing, and the next
     * access to the tenant asks the resolver again and runs under the tenant
     * it answers: no failure of the filter is kept for a later access.
     */
    @Test
    void after_a_technical_failure_in_the_filter_the_next_access_runs_under_the_tenant_the_resolver_answers() {
        UUID recovered = UUID.fromString("00000000-0000-0000-0000-0000000000dd");
        AtomicInteger asked = new AtomicInteger();
        TenantResolver failingOnce = () -> {
            if (asked.incrementAndGet() == 1) {
                throw new IllegalStateException("database stopped");
            }
            return recovered;
        };
        ThreadLocalTenantContext context = new ThreadLocalTenantContext();
        context.resolver = failingOnce;
        TenantRequestFilter filter = filter(context, failingOnce);
        Map<String, Object> properties = new HashMap<>();

        assertThatCode(() -> filter.filter(request(properties))).doesNotThrowAnyException();
        assertThat(asked).as("the filter asked the resolver once, and it failed").hasValue(1);
        assertThat(properties).as("no binding in the filter, so no handle is stored").isEmpty();
        assertThat(context.current())
            .as("the next access asks the resolver again and answers the tenant it now returns")
            .isEqualTo(UUID.fromString("00000000-0000-0000-0000-0000000000dd"));
        assertThat(asked).hasValue(2);
    }

    /**
     * A resolver that refuses the request with a {@link WebApplicationException}
     * refuses it at the HTTP boundary: the request filter throws the same
     * exception, unchanged, and binds nothing.
     */
    @Test
    void a_refusal_of_the_resolver_stays_a_refusal_at_the_http_boundary() {
        NotAuthorizedException refused = new NotAuthorizedException("no tenant for this caller", new UnauthorizedResponse());
        TenantResolver refusing = () -> {
            throw refused;
        };
        ThreadLocalTenantContext context = new ThreadLocalTenantContext();
        context.resolver = refusing;
        Map<String, Object> properties = new HashMap<>();

        assertThatThrownBy(() -> filter(context, refusing).filter(request(properties)))
            .isSameAs(refused);
        assertThat(properties).isEmpty();
        assertThatThrownBy(context::current).isSameAs(refused);
    }

    /**
     * On the success path the filter resolves once and binds once: two
     * accesses inside the request ask the resolver no second time, and the
     * response leaves the thread without the binding.
     */
    @Test
    void the_success_path_resolves_once_per_request_and_the_response_clears_the_binding() {
        AtomicInteger asked = new AtomicInteger();
        TenantResolver counting = () -> {
            asked.incrementAndGet();
            return CONFIGURED;
        };
        ThreadLocalTenantContext context = new ThreadLocalTenantContext();
        context.resolver = counting;
        TenantRequestFilter filter = filter(context, counting);
        Map<String, Object> properties = new HashMap<>();
        ContainerRequestContext request = request(properties);

        filter.filter(request);
        assertThat(context.current()).isEqualTo(CONFIGURED);
        assertThat(context.current()).isEqualTo(CONFIGURED);
        assertThat(asked).as("one resolution per request, however often the tenant is read").hasValue(1);

        filter.filter(request, null);
        assertThat(properties).isEmpty();
        assertThat(context.current()).as("unbound, the resolver is asked again").isEqualTo(CONFIGURED);
        assertThat(asked).hasValue(2);
    }

    /**
     * Fail closed after a technical failure of the resolver: no access to the
     * tenant answers one, in the request or after it, and no replacement
     * tenant or default stands in for the failed resolution.
     */
    @Test
    void after_a_technical_failure_of_the_resolver_no_access_answers_a_tenant() {
        AtomicInteger asked = new AtomicInteger();
        TenantResolver failing = () -> {
            asked.incrementAndGet();
            throw new IllegalStateException("database stopped");
        };
        ThreadLocalTenantContext context = new ThreadLocalTenantContext();
        context.resolver = failing;
        TenantRequestFilter filter = filter(context, failing);
        ContainerRequestContext request = request(new HashMap<>());

        assertThatCode(() -> filter.filter(request)).doesNotThrowAnyException();
        for (int access = 0; access < 3; access++) {
            assertThatThrownBy(context::current)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("database stopped");
        }
        filter.filter(request, null);
        assertThatThrownBy(context::current)
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("database stopped");
        assertThat(asked).as("every access asked the resolver, none was answered from a stand-in").hasValue(5);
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

    /**
     * A 401 answer the refusal can carry. The kit's class path has no
     * implementation of Jakarta REST, so {@code Response.status(...)} finds no
     * {@code RuntimeDelegate}; the exception reads the status and nothing else.
     */
    private static final class UnauthorizedResponse extends Response {
        @Override public int getStatus() { return Status.UNAUTHORIZED.getStatusCode(); }
        @Override public StatusType getStatusInfo() { return Status.UNAUTHORIZED; }
        @Override public Object getEntity() { throw new UnsupportedOperationException(); }
        @Override public <T> T readEntity(Class<T> type) { throw new UnsupportedOperationException(); }
        @Override public <T> T readEntity(GenericType<T> type) { throw new UnsupportedOperationException(); }
        @Override public <T> T readEntity(Class<T> type, Annotation[] annotations) { throw new UnsupportedOperationException(); }
        @Override public <T> T readEntity(GenericType<T> type, Annotation[] annotations) { throw new UnsupportedOperationException(); }
        @Override public boolean hasEntity() { return false; }
        @Override public boolean bufferEntity() { return false; }
        @Override public void close() { throw new UnsupportedOperationException(); }
        @Override public MediaType getMediaType() { throw new UnsupportedOperationException(); }
        @Override public Locale getLanguage() { throw new UnsupportedOperationException(); }
        @Override public int getLength() { return -1; }
        @Override public Set<String> getAllowedMethods() { throw new UnsupportedOperationException(); }
        @Override public Map<String, NewCookie> getCookies() { throw new UnsupportedOperationException(); }
        @Override public EntityTag getEntityTag() { throw new UnsupportedOperationException(); }
        @Override public Date getDate() { throw new UnsupportedOperationException(); }
        @Override public Date getLastModified() { throw new UnsupportedOperationException(); }
        @Override public URI getLocation() { throw new UnsupportedOperationException(); }
        @Override public Set<Link> getLinks() { throw new UnsupportedOperationException(); }
        @Override public boolean hasLink(String relation) { return false; }
        @Override public Link getLink(String relation) { throw new UnsupportedOperationException(); }
        @Override public Link.Builder getLinkBuilder(String relation) { throw new UnsupportedOperationException(); }
        @Override public MultivaluedMap<String, Object> getMetadata() { throw new UnsupportedOperationException(); }
        @Override public MultivaluedMap<String, String> getStringHeaders() { throw new UnsupportedOperationException(); }
        @Override public String getHeaderString(String name) { throw new UnsupportedOperationException(); }
    }
}
