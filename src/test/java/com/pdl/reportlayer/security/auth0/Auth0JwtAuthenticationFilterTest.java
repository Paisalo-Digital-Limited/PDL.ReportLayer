package com.pdl.reportlayer.security.auth0;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class Auth0JwtAuthenticationFilterTest {

    private Auth0JwtAuthenticationFilter filter;
    private Auth0JwtValidator jwtValidator;

    @BeforeEach
    void setUp() {
        jwtValidator = mock(Auth0JwtValidator.class);
        Auth0Properties auth0Properties = mock(Auth0Properties.class);
        filter = new Auth0JwtAuthenticationFilter(jwtValidator, auth0Properties);
        ReflectionTestUtils.setField(filter, "publicPaths", List.of());
        ReflectionTestUtils.setField(filter, "activeProfile", "prod");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/actuator/health/liveness",
            "/swagger-ui/index.html",
            "/api-docs/swagger",
            "/v3/api-docs/swagger"
    })
    @DisplayName("bypasses auth for actuator and API docs")
    void bypassesAuthForPublicCallbacks(String path) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain filterChain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, filterChain);

        assertThat(response.getStatus()).isNotEqualTo(401);
        verify(filterChain).doFilter(request, response);
        verifyNoInteractions(jwtValidator);
    }

    @Test
    @DisplayName("returns 401 for protected path without token in non-local profile")
    void rejectsProtectedPathWithoutToken() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/tasks");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain filterChain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("Missing authentication token");
        verifyNoInteractions(jwtValidator);
        Mockito.verifyNoInteractions(filterChain);
    }

    @Test
    @DisplayName("does not rewrite a downstream 429 as authentication failure")
    void preservesDownstreamRateLimitResponse() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/tasks");
        request.addHeader("Authorization", "Bearer token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain filterChain = (req, res) -> {
            HttpServletResponse httpResponse = (HttpServletResponse) res;
            httpResponse.setStatus(429);
            httpResponse.getWriter().write("{\"error\":\"Rate limit exceeded\"}");
            throw new jakarta.servlet.ServletException("Rate limit exceeded for resource: /api/v1/tasks");
        };

        JwtClaims claims = new JwtClaims();
        claims.setSubject("user-1");
        claims.setEmail("user@example.com");
        claims.setRoles(Set.of());
        claims.setPermissions(Set.of());
        when(jwtValidator.validateToken("token")).thenReturn(claims);

        filter.doFilterInternal(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(429);
        assertThat(response.getContentAsString()).contains("Rate limit exceeded");
        assertThat(response.getContentAsString()).doesNotContain("Authentication failed");
    }
}
