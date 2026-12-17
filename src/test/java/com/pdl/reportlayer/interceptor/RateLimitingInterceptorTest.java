package com.pdl.reportlayer.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RateLimitingInterceptorTest {

  @Mock
  private HttpServletRequest request;

  @Mock
  private HttpServletResponse response;

  private RateLimitingInterceptor interceptor;
  private StringWriter responseBody;

  @BeforeEach
  void setUp() throws Exception {
    interceptor = new RateLimitingInterceptor();
    ReflectionTestUtils.setField(interceptor, "rateLimitEnabled", true);
    ReflectionTestUtils.setField(interceptor, "requestsPerMinute", 2);
    ReflectionTestUtils.setField(interceptor, "requestsPerHour", 1000);

    responseBody = new StringWriter();
    when(request.getRemoteAddr()).thenReturn("192.168.1.10");
    when(request.getRequestURI()).thenReturn("/api/test");
    when(request.getUserPrincipal()).thenReturn(null);
    when(request.getHeader("X-API-Key")).thenReturn(null);
    when(request.getHeader("X-Forwarded-For")).thenReturn(null);
    when(request.getHeader("X-Real-IP")).thenReturn(null);
    when(response.getWriter()).thenReturn(new PrintWriter(responseBody));
  }

  @Test
  void preHandle_whenWithinLimit_allowsRequestsAndSetsRemainingHeader() throws Exception {
    assertThat(interceptor.preHandle(request, response, new Object())).isTrue();
    assertThat(interceptor.preHandle(request, response, new Object())).isTrue();

    verify(response, times(2)).addHeader(eq("X-Rate-Limit-Remaining"), anyString());
  }

  @Test
  void preHandle_whenLimitExceeded_sets429AndBlocksWithoutThrowing() throws Exception {
    assertThat(interceptor.preHandle(request, response, new Object())).isTrue();
    assertThat(interceptor.preHandle(request, response, new Object())).isTrue();

    assertThat(interceptor.preHandle(request, response, new Object())).isFalse();

    verify(response).setStatus(429);
    verify(response).setContentType("application/json");
    verify(response).addHeader(eq("X-Rate-Limit-Retry-After-Seconds"), anyString());
    assertThat(responseBody.toString()).contains("Rate limit exceeded");
  }

  @Test
  void preHandle_whenRateLimitDisabled_allowsUnlimitedRequests() throws Exception {
    ReflectionTestUtils.setField(interceptor, "rateLimitEnabled", false);

    for (int i = 0; i < 5; i++) {
      assertThat(interceptor.preHandle(request, response, new Object())).isTrue();
    }
  }
}
