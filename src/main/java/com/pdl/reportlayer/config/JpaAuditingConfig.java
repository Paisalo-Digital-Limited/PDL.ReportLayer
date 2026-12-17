package com.pdl.reportlayer.config;

import com.pdl.reportlayer.security.auth0.Auth0Principal;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * JPA Auditing configuration that provides:
 * - Custom DateTimeProvider returning OffsetDateTime for @CreatedDate/@LastModifiedDate fields
 * - AuditorAware for @CreatedBy/@LastModifiedBy fields (extracted from JWT Bearer token)
 */
@Configuration
@EnableJpaAuditing(dateTimeProviderRef = "offsetDateTimeProvider", auditorAwareRef = "auditorProvider")
public class JpaAuditingConfig {

    /**
     * Custom DateTimeProvider that returns OffsetDateTime.
     * Required because BaseEntity uses OffsetDateTime for audit timestamp fields.
     */
    @Bean
    public DateTimeProvider offsetDateTimeProvider() {
        return () -> Optional.of(OffsetDateTime.now());
    }

    /**
     * AuditorAware implementation that extracts the current user from JWT Bearer token.
     * Uses the Auth0 subject (user ID) from the authenticated principal.
     * Returns "SYSTEM" if no authentication is present.
     */
    @Bean
    public AuditorAware<String> auditorProvider() {
        return () -> {
            SecurityContext context = SecurityContextHolder.getContext();
            if (context == null) {
                return Optional.of("SYSTEM");
            }

            Authentication authentication = context.getAuthentication();
            if (authentication == null || !authentication.isAuthenticated()) {
                return Optional.of("SYSTEM");
            }

            Object principal = authentication.getPrincipal();
            if (principal instanceof Auth0Principal auth0Principal) {
                // Extract Auth0 subject (user ID) from JWT claims
                return Optional.of(auth0Principal.getName());
            }

            // Fallback to authentication name
            String name = authentication.getName();
            if (name != null && !name.isBlank() && !"anonymousUser".equals(name)) {
                return Optional.of(name);
            }

            return Optional.of("SYSTEM");
        };
    }
}
