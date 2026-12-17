package com.pdl.reportlayer.security.kong;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pdl.reportlayer.exception.ErrorCode;
import com.pdl.reportlayer.exception.SecurityException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(MockitoExtension.class)
class KongGatewayValidatorTest {

  private static final String KONG_URL = "http://kong.test/consumers/validate";
  private static final String KONG_HEADER = "X-Kong-JWT";

  @Mock
  private RestTemplate restTemplate;

  @Mock
  private ObjectMapper objectMapper;

  private KongGatewayValidator validator;

  @BeforeEach
  void setUp() {
    validator = new KongGatewayValidator(restTemplate, objectMapper);
    ReflectionTestUtils.setField(validator, "kongValidationUrl", KONG_URL);
    ReflectionTestUtils.setField(validator, "kongHeaderName", KONG_HEADER);
  }

  @Test
  void validateWithKong_whenKongHeaderNull_returnsInvalid() {
    KongGatewayValidator.KongValidationResult result =
        validator.validateWithKong("bearer-token", null);

    assertThat(result.isValid()).isFalse();
    assertThat(result.getReason()).isEqualTo("Kong JWT header missing");
    assertThat(result.getConsumerInfo()).isNull();
  }

  @Test
  void validateWithKong_whenKongHeaderEmpty_returnsInvalid() {
    KongGatewayValidator.KongValidationResult result =
        validator.validateWithKong("bearer-token", "");

    assertThat(result.isValid()).isFalse();
    assertThat(result.getReason()).isEqualTo("Kong JWT header missing");
  }

  @Test
  void validateWithKong_whenInvalidJwtFormat_throwsSecurityException() {
    assertThatThrownBy(() -> validator.validateWithKong("bearer-token", "not-a-valid-jwt"))
        .isInstanceOf(SecurityException.class)
        .satisfies(ex -> assertThat(((SecurityException) ex).getErrorCode())
            .isEqualTo(ErrorCode.KONG_VALIDATION_FAILED))
        .hasMessageContaining("Kong gateway validation failed");
  }

  @Test
  void validateWithKong_whenJwtHasWrongPartCount_throwsSecurityException() {
    assertThatThrownBy(() -> validator.validateWithKong("bearer-token", "header.payload"))
        .isInstanceOf(SecurityException.class)
        .extracting(ex -> ((SecurityException) ex).getErrorCode())
        .isEqualTo(ErrorCode.KONG_VALIDATION_FAILED);
  }
}
