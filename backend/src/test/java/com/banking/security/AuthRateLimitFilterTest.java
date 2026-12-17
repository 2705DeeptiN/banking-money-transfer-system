package com.banking.security;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;

class AuthRateLimitFilterTest {
    private final AtomicLong clock = new AtomicLong();
    private final AuthRateLimitFilter filter = new AuthRateLimitFilter(new ObjectMapper(), clock::get, 2, false);

    @Test
    void railwayQuotaFollowsClientAcrossProxiesOnlyWhenEnabled() {
        var edge = new AuthRateLimitFilter(new ObjectMapper(), clock::get, 2, true);
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Real-IP", "192.0.2.14");
        request.addHeader("X-Forwarded-For", "192.0.2.55");
        assertThat(filter.clientKey(request)).isEqualTo("10.0.0.1");
        assertThat(edge.clientKey(request)).isEqualTo("192.0.2.14");
        request.setRemoteAddr("10.0.0.2");
        assertThat(edge.clientKey(request)).isEqualTo("192.0.2.14");
        request.addHeader("X-Real-IP", "192.0.2.18");
        assertThat(edge.clientKey(request)).isEqualTo("unknown");
    }

    @Test
    void invalidHeadersShareFallbackAndIpv6UsesCanonicalRepresentation() {
        var edge = new AuthRateLimitFilter(new ObjectMapper(), clock::get, 2, true);
        var request = new MockHttpServletRequest();
        assertThat(edge.clientKey(request)).isEqualTo("unknown");
        request.addHeader("X-Real-IP", "example.org");
        assertThat(edge.clientKey(request)).isEqualTo("unknown");
        request.removeHeader("X-Real-IP");
        request.addHeader("X-Real-IP", "2001:db8::1");
        assertThat(edge.clientKey(request)).isEqualTo("2001:db8:0:0:0:0:0:1");
    }

    @Test
    void concurrentAttemptsUseIndependentAtomicQuotas() {
        assertThat(IntStream.range(0, 100).parallel()
                .filter(i -> filter.retryAfter("peer", true) == 0).count()).isEqualTo(15);
        assertThat(IntStream.range(0, 100).parallel()
                .filter(i -> filter.retryAfter("peer", false) == 0).count()).isEqualTo(10);
    }

    @Test
    void fullMapRejectsNewKeysUntilWindowExpires() {
        assertThat(filter.retryAfter("a", true)).isZero();
        assertThat(filter.retryAfter("b", true)).isZero();
        assertThat(filter.retryAfter("c", true)).isEqualTo(60);
        assertThat(filter.retryAfter("a", true)).isZero();
        clock.set(TimeUnit.MINUTES.toNanos(1) - 1);
        assertThat(filter.retryAfter("c", true)).isOne();
        clock.incrementAndGet();
        assertThat(filter.retryAfter("c", true)).isZero();
    }
}
