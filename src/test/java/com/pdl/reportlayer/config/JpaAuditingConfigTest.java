package com.pdl.reportlayer.config;

import com.pdl.reportlayer.security.auth0.Auth0Principal;
import com.pdl.reportlayer.security.auth0.JwtClaims;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.AuditorAware;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAccessor;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class JpaAuditingConfigTest {

    private final JpaAuditingConfig config = new JpaAuditingConfig();
    private AuditorAware<String> auditorProvider;

    @BeforeEach
    void setUp() {
        auditorProvider = config.auditorProvider();
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void offsetDateTimeProvider_returnsCurrentOffsetDateTime() {
        OffsetDateTime before = OffsetDateTime.now().minusSeconds(1);
        Optional<? extends TemporalAccessor> result = config.offsetDateTimeProvider().getNow();
        OffsetDateTime after = OffsetDateTime.now().plusSeconds(1);

        assertThat(result).isPresent();
        OffsetDateTime resolved = OffsetDateTime.from(result.get());
        assertThat(resolved).isBetween(before, after);
        assertThat(ChronoUnit.SECONDS.between(before, resolved)).isLessThanOrEqualTo(2);
    }

    @Test
    void auditorProvider_withoutAuthentication_returnsSystem() {
        assertThat(auditorProvider.getCurrentAuditor()).contains("SYSTEM");
    }

    @Test
    void auditorProvider_withUnauthenticatedToken_returnsSystem() {
        TestingAuthenticationToken authentication =
            new TestingAuthenticationToken("user", "credentials");
        authentication.setAuthenticated(false);
        SecurityContextHolder.getContext().setAuthentication(authentication);

        assertThat(auditorProvider.getCurrentAuditor()).contains("SYSTEM");
    }

    @Test
    void auditorProvider_withAuth0Principal_returnsSubject() {
        JwtClaims claims = new JwtClaims();
        claims.setSubject("auth0|user-123");
        Auth0Principal principal = new Auth0Principal(claims);
        TestingAuthenticationToken authentication = new TestingAuthenticationToken(principal, null);
        authentication.setAuthenticated(true);
        SecurityContextHolder.getContext().setAuthentication(authentication);

        assertThat(auditorProvider.getCurrentAuditor()).contains("auth0|user-123");
    }

    @Test
    void auditorProvider_withAuthenticatedName_returnsName() {
        TestingAuthenticationToken authentication = new TestingAuthenticationToken("jane.doe", null);
        authentication.setAuthenticated(true);
        SecurityContextHolder.getContext().setAuthentication(authentication);

        assertThat(auditorProvider.getCurrentAuditor()).contains("jane.doe");
    }

    @Test
    void auditorProvider_withAnonymousUser_returnsSystem() {
        TestingAuthenticationToken authentication = new TestingAuthenticationToken("anonymousUser", null);
        authentication.setAuthenticated(true);
        SecurityContextHolder.getContext().setAuthentication(authentication);

        assertThat(auditorProvider.getCurrentAuditor()).contains("SYSTEM");
    }
}
