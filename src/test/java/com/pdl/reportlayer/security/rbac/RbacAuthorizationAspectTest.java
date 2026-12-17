package com.pdl.reportlayer.security.rbac;

import com.pdl.reportlayer.exception.SecurityException;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.lang.reflect.Method;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RbacAuthorizationAspectTest {

  @Mock
  private JoinPoint joinPoint;

  @Mock
  private MethodSignature methodSignature;

  @InjectMocks
  private RbacAuthorizationAspect aspect;

  @BeforeEach
  void setUp() throws NoSuchMethodException {
    Method method = RbacAuthorizationAspectTest.class.getDeclaredMethod("sampleMethod");
    when(joinPoint.getSignature()).thenReturn(methodSignature);
    when(methodSignature.getMethod()).thenReturn(method);
  }

  @AfterEach
  void clearContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void checkRole_whenAuthenticatedWithRole_succeeds() {
    SecurityContextHolder.getContext().setAuthentication(
        new TestingAuthenticationToken("user", "n/a",
            List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));

    RequiresRole requiresRole = createRequiresRole(new String[] {"ROLE_ADMIN"}, RequiresRole.Logical.OR);

    assertThatCode(() -> aspect.checkRole(joinPoint, requiresRole)).doesNotThrowAnyException();
  }

  @Test
  void checkRole_whenNotAuthenticated_throws() {
    RequiresRole requiresRole = createRequiresRole(new String[] {"ROLE_ADMIN"}, RequiresRole.Logical.OR);

    assertThatThrownBy(() -> aspect.checkRole(joinPoint, requiresRole))
        .isInstanceOf(SecurityException.class)
        .hasMessageContaining("Not authenticated");
  }

  @Test
  void checkRole_whenMissingRequiredRole_throwsInsufficientPrivileges() {
    SecurityContextHolder.getContext().setAuthentication(
        new TestingAuthenticationToken("user", "n/a",
            List.of(new SimpleGrantedAuthority("ROLE_USER"))));

    RequiresRole requiresRole = createRequiresRole(new String[] {"ROLE_ADMIN"}, RequiresRole.Logical.OR);

    assertThatThrownBy(() -> aspect.checkRole(joinPoint, requiresRole))
        .isInstanceOf(SecurityException.class)
        .extracting("errorCode")
        .isEqualTo(com.pdl.reportlayer.exception.ErrorCode.INSUFFICIENT_PRIVILEGES);
  }

  @Test
  void checkPermission_whenRoleMapsToPermission_succeeds() {
    SecurityContextHolder.getContext().setAuthentication(
        new TestingAuthenticationToken("user", "n/a",
            List.of(new SimpleGrantedAuthority(Role.ADMIN.getName()))));

    RequiresPermission requiresPermission = createRequiresPermission(
        new String[] {Permission.USER_READ.getValue()}, RequiresPermission.Logical.OR);

    assertThatCode(() -> aspect.checkPermission(joinPoint, requiresPermission))
        .doesNotThrowAnyException();
  }

  private static RequiresRole createRequiresRole(String[] roles, RequiresRole.Logical logical) {
    return new RequiresRole() {
      @Override
      public Class<RequiresRole> annotationType() {
        return RequiresRole.class;
      }

      @Override
      public String[] value() {
        return roles;
      }

      @Override
      public Logical logical() {
        return logical;
      }
    };
  }

  private static RequiresPermission createRequiresPermission(
      String[] permissions, RequiresPermission.Logical logical) {
    return new RequiresPermission() {
      @Override
      public Class<RequiresPermission> annotationType() {
        return RequiresPermission.class;
      }

      @Override
      public String[] value() {
        return permissions;
      }

      @Override
      public Logical logical() {
        return logical;
      }
    };
  }

  @SuppressWarnings("unused")
  private void sampleMethod() {
  }
}
