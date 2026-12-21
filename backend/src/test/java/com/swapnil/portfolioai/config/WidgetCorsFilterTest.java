package com.swapnil.portfolioai.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.*;

class WidgetCorsFilterTest {
    private static final String SITE = "https://portfolio.example";

    private MockHttpServletResponse preflight(String allowed, String origin, String path,
            String method, String headers) throws Exception {
        var req = new MockHttpServletRequest("OPTIONS", path);
        req.addHeader("Origin", origin);
        req.addHeader("Access-Control-Request-Method", method);
        req.addHeader("Access-Control-Request-Headers", headers);
        var res = new MockHttpServletResponse();
        new WidgetCorsFilter(allowed).doFilter(req, res, (r, s) -> fail("Preflight reached controller"));
        return res;
    }

    @Test void permitsConfiguredWidgetAndCustomHeader() throws Exception {
        var res = preflight("http://localhost:5501, " + SITE, SITE,
                "/api/conversations/abc/chat", "POST", "content-type,x-conversation-token");
        assertEquals(200, res.getStatus());
        assertEquals(SITE, res.getHeader("Access-Control-Allow-Origin"));
        assertNull(res.getHeader("Access-Control-Allow-Credentials"));
        assertTrue(res.getHeader("Access-Control-Allow-Headers").toLowerCase().contains("x-conversation-token"));
    }

    @Test void rejectsUnknownOriginsAndDefaultsToSameOrigin() throws Exception {
        for (String allowed : new String[]{"", "https://portfolio.example.evil"}) {
            var res = preflight(allowed, SITE, "/api/conversations", "POST", "Content-Type");
            assertEquals(403, res.getStatus());
            assertNull(res.getHeader("Access-Control-Allow-Origin"));
        }
    }

    @Test void brandingIsReadOnlyAndOwnerOperationsAreNeverCorsEnabled() throws Exception {
        String path = "/api/widget/config";
        var req = new MockHttpServletRequest("GET", path);
        req.addHeader("Origin", SITE);
        var res = new MockHttpServletResponse();
        new WidgetCorsFilter(SITE).doFilter(req, res, (r, s) -> res.setStatus(200));
        assertEquals(SITE, res.getHeader("Access-Control-Allow-Origin"));
        assertEquals(403, preflight(SITE, SITE, path, "POST", "Content-Type").getStatus());
        assertEquals(403, preflight(SITE, SITE, path, "GET", "X-Owner-Token").getStatus());
        assertNull(preflight(SITE, SITE, "/owner/resume/publish", "POST", "X-Owner-Token")
                .getHeader("Access-Control-Allow-Origin"));
    }

    @Test void limitsMethodsHeadersAndPaths() throws Exception {
        var response = preflight(SITE, SITE, "/api/chat", "POST", "Content-Type");
        assertNull(response.getHeader("Access-Control-Allow-Origin"));
        assertEquals(403, preflight(SITE, SITE, "/api/conversations", "PUT", "Content-Type").getStatus());
        assertEquals(403, preflight(SITE, SITE, "/api/conversations", "POST", "Authorization").getStatus());
    }

    @Test void rejectsWildcardsAndPaths() {
        for (String bad : new String[]{"*", "https://*.example", SITE + "/path", "null", "file:///tmp"}) {
            assertThrows(IllegalArgumentException.class, () -> new WidgetCorsFilter(bad));
        }
    }

    @Test void leavesSameOriginRequestsAlone() throws Exception {
        var req = new MockHttpServletRequest("POST", "/api/chat");
        var res = new MockHttpServletResponse();
        new ResponseHeaders().doFilter(req, res,
                (r, s) -> new WidgetCorsFilter("").doFilter(r, s, (in, out) -> res.setStatus(204)));
        assertEquals(204, res.getStatus());
        assertEquals("no-store", res.getHeader("Cache-Control"));
        assertEquals("nosniff", res.getHeader("X-Content-Type-Options"));
        assertEquals("no-referrer", res.getHeader("Referrer-Policy"));
    }
}
