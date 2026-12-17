package com.pdl.reportlayer.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;

class ExceptionTypesTest {

  @Test
  void errorCode_fromHttpStatus_mapsKnownStatuses() {
    assertThat(ErrorCode.fromHttpStatus(HttpStatus.BAD_REQUEST)).isEqualTo(ErrorCode.VALIDATION_ERROR);
    assertThat(ErrorCode.fromHttpStatus(HttpStatus.UNAUTHORIZED)).isEqualTo(ErrorCode.AUTHENTICATION_FAILED);
    assertThat(ErrorCode.fromHttpStatus(HttpStatus.NOT_FOUND)).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    assertThat(ErrorCode.fromHttpStatus(HttpStatus.TOO_MANY_REQUESTS)).isEqualTo(ErrorCode.RATE_LIMIT_EXCEEDED);
  }

  @Test
  void errorCode_fromHttpStatus_unknownFallsBackToGeneric() {
    assertThat(ErrorCode.fromHttpStatus(HttpStatus.IM_USED)).isEqualTo(ErrorCode.GENERIC_ERROR);
  }

  @Test
  void businessException_factoryMethods_setDetails() {
    BusinessException notFound = BusinessException.notFound("User", "u-1");
    assertThat(notFound.getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    assertThat(notFound.getDetails()).containsEntry("resource", "User");
    assertThat(notFound.getDetails()).containsEntry("id", "u-1");

    BusinessException duplicate = BusinessException.duplicate("Email", "a@b.com");
    assertThat(duplicate.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE_RESOURCE);

    BusinessException invalidState = BusinessException.invalidState("Order", "NEW", "SHIPPED");
    assertThat(invalidState.getErrorCode()).isEqualTo(ErrorCode.INVALID_STATE_TRANSITION);
  }

  @Test
  void securityException_factoryMethods_useExpectedCodes() {
    assertThat(SecurityException.invalidToken().getErrorCode()).isEqualTo(ErrorCode.INVALID_TOKEN);
    assertThat(SecurityException.sessionExpired().getErrorCode()).isEqualTo(ErrorCode.SESSION_EXPIRED);
    assertThat(SecurityException.accessDenied("/admin").getDetails()).containsEntry("resource", "/admin");
    assertThat(SecurityException.insufficientPrivileges("ADMIN").getDetails())
        .containsEntry("requiredRole", "ADMIN");
    assertThat(SecurityException.kongValidationFailed("timeout").getMessage())
        .contains("Kong gateway validation failed");
  }

  @Test
  void technicalException_rateLimitExceeded_usesRateLimitCode() {
    TechnicalException ex = TechnicalException.rateLimitExceeded("/api/sms");

    assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.RATE_LIMIT_EXCEEDED);
    assertThat(ex.getDetails()).containsEntry("resource", "/api/sms");
  }

  @Test
  void baseException_withDetail_isFluent() {
    BusinessException ex = (BusinessException) new BusinessException(ErrorCode.BUSINESS_RULE_VIOLATION, "rule broken")
        .withDetail("field", "amount");

    assertThat(ex.getMessage()).isEqualTo("rule broken");
    assertThat(ex.getDetails()).containsEntry("field", "amount");
  }

  @Test
  void problemDetail_builder_populatesAllFields() {
    ProblemDetail detail = ProblemDetail.builder()
        .type("https://api.example/problems/test")
        .title("Test")
        .status(400)
        .detail("detail")
        .instance("/api")
        .errorCode("ERR-002")
        .build();

    assertThat(detail.getTitle()).isEqualTo("Test");
    assertThat(detail.getStatus()).isEqualTo(400);
    assertThat(detail.getErrorCode()).isEqualTo("ERR-002");
  }
}
