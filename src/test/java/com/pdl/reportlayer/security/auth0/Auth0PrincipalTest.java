package com.pdl.reportlayer.security.auth0;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class Auth0PrincipalTest {

  private JwtClaims claims;
  private Auth0Principal principal;

  @BeforeEach
  void setUp() {
    claims = new JwtClaims();
    claims.setSubject("auth0|user-123");
    claims.setEmail("user@example.com");
    claims.setRoles(Set.of("ADMIN"));
    claims.setPermissions(Set.of("read:data"));
    principal = new Auth0Principal(claims);
  }

  @Test
  void getName_returnsSubjectFromClaims() {
    assertThat(principal.getName()).isEqualTo("auth0|user-123");
  }

  @Test
  void getEmail_returnsEmailFromClaims() {
    assertThat(principal.getEmail()).isEqualTo("user@example.com");
  }

  @Test
  void hasRole_delegatesToJwtClaims() {
    assertThat(principal.hasRole("ADMIN")).isTrue();
    assertThat(principal.hasRole("GUEST")).isFalse();
  }

  @Test
  void hasPermission_delegatesToJwtClaims() {
    assertThat(principal.hasPermission("read:data")).isTrue();
    assertThat(principal.hasPermission("write:data")).isFalse();
  }

  @Test
  void getName_whenSubjectNull_returnsNull() {
    claims.setSubject(null);

    assertThat(principal.getName()).isNull();
  }

  @Test
  void hasRole_whenClaimsRolesNull_returnsFalse() {
    claims.setRoles(null);

    assertThat(principal.hasRole("ADMIN")).isFalse();
  }

  @Test
  void hasPermission_whenClaimsPermissionsNull_returnsFalse() {
    claims.setPermissions(null);

    assertThat(principal.hasPermission("read:data")).isFalse();
  }
}
