package com.vftech.fluxopro.password;

import com.vftech.fluxopro.common.security.AuthRateLimitFilter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.*;

import static org.assertj.core.api.Assertions.*;

class AuthRateLimitFilterTest {

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-17T12:00:00Z"));
    private final AuthRateLimitFilter filter = new AuthRateLimitFilter(clock);

    private MockHttpServletResponse call(String method, String path, String ip) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRemoteAddr(ip);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    @Test
    void blocksRequestsAfterTheLimitAndTellsWhenToRetry() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThat(call("POST", "/auth/forgot-password", "1.1.1.1").getStatus()).isEqualTo(200);
        }

        MockHttpServletResponse blocked = call("POST", "/auth/forgot-password", "1.1.1.1");

        assertThat(blocked.getStatus()).isEqualTo(429);
        assertThat(blocked.getHeader("Retry-After")).isEqualTo("900");
    }

    @Test
    void countsEachIpSeparately() throws Exception {
        for (int i = 0; i < 6; i++) {
            call("POST", "/auth/forgot-password", "1.1.1.1");
        }

        assertThat(call("POST", "/auth/forgot-password", "2.2.2.2").getStatus()).isEqualTo(200);
    }

    @Test
    void startsANewWindowWhenTheOldOneEnds() throws Exception {
        for (int i = 0; i < 6; i++) {
            call("POST", "/auth/forgot-password", "1.1.1.1");
        }
        clock.advance(Duration.ofMinutes(15));

        assertThat(call("POST", "/auth/forgot-password", "1.1.1.1").getStatus()).isEqualTo(200);
    }

    @Test
    void ignoresOtherMethodsAndPaths() throws Exception {
        for (int i = 0; i < 50; i++) {
            assertThat(call("GET", "/auth/forgot-password", "1.1.1.1").getStatus()).isEqualTo(200);
            assertThat(call("POST", "/opportunities", "1.1.1.1").getStatus()).isEqualTo(200);
        }
    }

    private static class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
