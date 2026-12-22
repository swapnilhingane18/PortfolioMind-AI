package com.swapnil.portfolioai.operations;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ApiRateLimitFilterTest {
    @Test
    void resetsAtTheMinuteBoundaryAndBoundsMemory() {
        Clock clock = mock(Clock.class);
        when(clock.instant()).thenReturn(Instant.ofEpochSecond(59));
        var budget = new MinuteBudget(clock, 2, 1, 10);
        assertEquals(0, budget.tryAcquire("one"));
        assertEquals(1, budget.tryAcquire("two"));
        assertEquals(0, budget.tryAcquire("one"));
        assertEquals(1, budget.tryAcquire("one"));
        when(clock.instant()).thenReturn(Instant.ofEpochSecond(60));
        assertEquals(0, budget.tryAcquire("two"));
    }

    @Test
    void simultaneousRequestsShareOneBudget() {
        var budget = new MinuteBudget(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC), 5, 10, 10);
        long allowed = java.util.stream.IntStream.range(0, 100).parallel()
                .filter(i -> budget.tryAcquire("one") == 0).count();
        assertEquals(5, allowed);
    }

    @Test
    void rejectsInvalidLimits() {
        assertThrows(IllegalArgumentException.class, () -> new ApiRateLimitFilter(0, 1));
        assertThrows(IllegalArgumentException.class, () -> new ApiRateLimitFilter(1, 0));
    }

    @Test
    void globalCeilingCountsAcceptedRequestsAndResetsAcrossAllAddresses() {
        Clock clock = mock(Clock.class);
        when(clock.instant()).thenReturn(Instant.ofEpochSecond(59));
        var budget = new MinuteBudget(clock, 1, 100, 2);
        assertEquals(0, budget.tryAcquire("one"));
        assertEquals(1, budget.tryAcquire("one"));
        assertEquals(0, budget.tryAcquire("two"));
        assertEquals(1, budget.tryAcquire("three"));
        when(clock.instant()).thenReturn(Instant.ofEpochSecond(60));
        assertEquals(0, budget.tryAcquire("three"));
    }

    @Test
    void limitsPostsAcrossRoutesAndLeavesReadsAndDeletesAlone() throws Exception {
        var filter = new ApiRateLimitFilter(new MinuteBudget(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC), 1, 10, 10));
        assertEquals(204, call(filter, "POST", "/api/chat", "127.0.0.1").getStatus());
        var denied = call(filter, "POST", "/api/rag/chat", "127.0.0.1");
        assertEquals(429, denied.getStatus());
        assertTrue(Integer.parseInt(denied.getHeader("Retry-After")) > 0);
        assertTrue(denied.getContentAsString().contains("Too many requests"));
        assertEquals(204, call(filter, "POST", "/api/chat", "127.0.0.2").getStatus());
        for (String method : new String[]{"GET", "DELETE", "OPTIONS"}) {
            assertEquals(204, call(filter, method, "/api/conversations", "127.0.0.1").getStatus());
        }
    }

    private MockHttpServletResponse call(ApiRateLimitFilter filter, String method,
            String path, String address) throws Exception {
        var req = new MockHttpServletRequest(method, path);
        req.setRemoteAddr(address);
        var response = new MockHttpServletResponse();
        filter.doFilter(req, response, (incoming, outgoing) -> response.setStatus(204));
        return response;
    }
}
