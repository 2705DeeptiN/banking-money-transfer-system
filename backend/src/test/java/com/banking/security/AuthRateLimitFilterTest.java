package com.banking.security;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;

class AuthRateLimitFilterTest {
    private final AtomicLong clock = new AtomicLong();
    private final AuthRateLimitFilter filter = new AuthRateLimitFilter(new ObjectMapper(), clock::get, 2);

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
