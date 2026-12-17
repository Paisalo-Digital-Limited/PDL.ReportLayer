package com.pdl.reportlayer.security.auth0;

import com.pdl.reportlayer.logging.StructuredLogger;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class Auth0JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final StructuredLogger log = StructuredLogger.getLogger(Auth0JwtAuthenticationFilter.class);
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String AUTHORIZATION_HEADER = "Authorization";

    private final Auth0JwtValidator jwtValidator;
    private final Auth0Properties auth0Properties;

    @Value("#{'${application.security.public-paths:}'.split(',')}")
    private List<String> publicPaths;

    @Value("${spring.profiles.active:local}")
    private String activeProfile;

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        try {
            // Check if path should bypass authentication
            if (shouldBypass(request)) {
                filterChain.doFilter(request, response);
                return;
            }

            String jwt = extractToken(request);

            if (StringUtils.hasText(jwt)) {
                // Validate token with Auth0
                JwtClaims claims = jwtValidator.validateToken(jwt);

                MDC.put("userId", claims.getSubject());
                MDC.put("userEmail", claims.getEmail());

                // Create authorities from roles and permissions
                List<SimpleGrantedAuthority> authorities = claims.getRoles().stream()
                    .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                    .collect(Collectors.toList());

                // Add permissions as authorities too
                claims.getPermissions().forEach(permission ->
                    authorities.add(new SimpleGrantedAuthority(permission)));

                // Create authentication token
                Auth0Principal principal = new Auth0Principal(claims);
                UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(principal, null, authorities);

                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);

                log.withEvent("auth0_authentication_success")
                    .with("subject", claims.getSubject())
                    .with("roles", claims.getRoles())
                    .info("User authenticated via Auth0");
            } else if (!"local".equals(activeProfile)) {
                // In non-local environments, require authentication
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.getWriter().write("{\"error\":\"Missing authentication token\"}");
                return;
            }

            filterChain.doFilter(request, response);

        } catch (Exception ex) {
            log.withEvent("auth0_authentication_error")
                .withError(ex)
                .error("Authentication filter error");

            if (response.isCommitted() || (response.getStatus() != HttpServletResponse.SC_OK && response.getStatus() != 0)) {
                return;
            }

            SecurityContextHolder.clearContext();
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.getWriter().write("{\"error\":\"Authentication failed: " + ex.getMessage() + "\"}");
        }
    }

    private String extractToken(HttpServletRequest request) {
        String bearerToken = request.getHeader(AUTHORIZATION_HEADER);

        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith(BEARER_PREFIX)) {
            return bearerToken.substring(BEARER_PREFIX.length());
        }

        // Check for token in query parameter (for WebSocket connections)
        String tokenParam = request.getParameter("token");
        if (StringUtils.hasText(tokenParam)) {
            return tokenParam;
        }

        return null;
    }

    private boolean shouldBypass(HttpServletRequest request) {
        String path = getPathWithinApplication(request);

        // Always bypass certain paths
        if (pathMatcher.match("/actuator/**", path) ||
            pathMatcher.match("/swagger-ui/**", path) ||
            pathMatcher.match("/api-docs/**", path) ||
            pathMatcher.match("/v3/api-docs/**", path)) {
            return true;
        }

        // Check configured public paths
        return publicPaths.stream()
            .anyMatch(pattern -> pathMatcher.match(pattern.trim(), path));

    }

    private String getPathWithinApplication(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();

        if (StringUtils.hasText(contextPath) && StringUtils.hasText(uri) && uri.startsWith(contextPath)) {
            String withinApp = uri.substring(contextPath.length());
            return StringUtils.hasText(withinApp) ? withinApp : "/";
        }

        return StringUtils.hasText(uri) ? uri : "/";
    }
}