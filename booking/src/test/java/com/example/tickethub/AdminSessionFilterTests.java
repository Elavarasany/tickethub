package com.example.tickethub;

import com.example.tickethub.admin.AdminSecurityConfig;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.web.filter.OncePerRequestFilter;

import static org.junit.jupiter.api.Assertions.*;

class AdminSessionFilterTests {

    private final OncePerRequestFilter filter = new AdminSecurityConfig().adminSessionFilter();

    @Test
    void allAdminApiRoutesRequireAnAdminSession() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/admin/auth/check");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        assertNull(chain.getRequest());
    }

    @Test
    void privilegedSeatGenerationRequiresAnAdminSession() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/seats/generate");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());
    }

    @Test
    void loginAndCsrfBootstrapRemainPublic() throws Exception {
        for (String path : new String[]{"/api/admin/auth/login", "/api/admin/auth/csrf"}) {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain chain = new MockFilterChain();

            filter.doFilter(request, response, chain);

            assertNotNull(chain.getRequest(), path + " should reach the next filter");
        }
    }

    @Test
    void authenticatedAdminCanReachAdminApi() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/admin/tables");
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("ADMIN_LOGGED_IN", true);
        request.setSession(session);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertNotNull(chain.getRequest());
        assertEquals(200, response.getStatus());
    }
}