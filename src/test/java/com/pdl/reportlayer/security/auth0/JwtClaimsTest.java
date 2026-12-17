package com.pdl.reportlayer.security.auth0;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class JwtClaimsTest {

  private JwtClaims claims;

  @BeforeEach
  void setUp() {
    claims = new JwtClaims();
  }

  @Test
  void hasRole_whenRolesNull_returnsFalse() {
    claims.setRoles(null);

    assertThat(claims.hasRole("ADMIN")).isFalse();
  }

  @Test
  void hasRole_whenRolesPopulated_matchesContainedRole() {
    claims.setRoles(Set.of("ADMIN", "USER"));

    assertThat(claims.hasRole("ADMIN")).isTrue();
    assertThat(claims.hasRole("GUEST")).isFalse();
  }

  @Test
  void hasPermission_whenPermissionsNull_returnsFalse() {
    claims.setPermissions(null);

    assertThat(claims.hasPermission("read:reports")).isFalse();
  }

  @Test
  void hasPermission_whenPermissionsPopulated_matchesContainedPermission() {
    claims.setPermissions(Set.of("read:reports", "write:reports"));

    assertThat(claims.hasPermission("read:reports")).isTrue();
    assertThat(claims.hasPermission("delete:reports")).isFalse();
  }

  @Test
  void hasAnyRole_whenRolesNull_returnsFalse() {
    claims.setRoles(null);

    assertThat(claims.hasAnyRole("ADMIN", "USER")).isFalse();
  }

  @Test
  void hasAnyRole_whenRolesPopulated_returnsTrueIfAnyMatch() {
    claims.setRoles(Set.of("USER"));

    assertThat(claims.hasAnyRole("ADMIN", "USER")).isTrue();
    assertThat(claims.hasAnyRole("ADMIN", "GUEST")).isFalse();
  }

  @Test
  void hasAllRoles_whenRolesNull_returnsFalse() {
    claims.setRoles(null);

    assertThat(claims.hasAllRoles("ADMIN", "USER")).isFalse();
  }

  @Test
  void hasAllRoles_whenRolesPopulated_requiresEveryRole() {
    claims.setRoles(Set.of("ADMIN", "USER", "AUDITOR"));

    assertThat(claims.hasAllRoles("ADMIN", "USER")).isTrue();
    assertThat(claims.hasAllRoles("ADMIN", "GUEST")).isFalse();
  }

  @Test
  void hasAnyPermission_whenPermissionsNull_returnsFalse() {
    claims.setPermissions(null);

    assertThat(claims.hasAnyPermission("read:reports", "write:reports")).isFalse();
  }

  @Test
  void hasAnyPermission_whenPermissionsPopulated_returnsTrueIfAnyMatch() {
    claims.setPermissions(Set.of("read:reports"));

    assertThat(claims.hasAnyPermission("read:reports", "write:reports")).isTrue();
    assertThat(claims.hasAnyPermission("delete:reports", "admin:all")).isFalse();
  }

  @Test
  void hasAllPermissions_whenPermissionsNull_returnsFalse() {
    claims.setPermissions(null);

    assertThat(claims.hasAllPermissions("read:reports", "write:reports")).isFalse();
  }

  @Test
  void hasAllPermissions_whenPermissionsPopulated_requiresEveryPermission() {
    claims.setPermissions(Set.of("read:reports", "write:reports", "admin:all"));

    assertThat(claims.hasAllPermissions("read:reports", "write:reports")).isTrue();
    assertThat(claims.hasAllPermissions("read:reports", "delete:reports")).isFalse();
  }

  @Test
  void hasAnyRole_withNoArguments_returnsFalseWhenRolesPopulated() {
    claims.setRoles(Set.of("ADMIN"));

    assertThat(claims.hasAnyRole()).isFalse();
  }

  @Test
  void hasAllRoles_withNoArguments_returnsTrueWhenRolesPopulated() {
    claims.setRoles(Set.of("ADMIN"));

    assertThat(claims.hasAllRoles()).isTrue();
  }
}
