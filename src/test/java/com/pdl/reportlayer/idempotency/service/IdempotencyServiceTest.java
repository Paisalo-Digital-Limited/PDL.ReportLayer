package com.pdl.reportlayer.idempotency.service;

import com.pdl.reportlayer.idempotency.exception.IdempotencyException;
import com.pdl.reportlayer.idempotency.model.IdempotencyConfig;
import com.pdl.reportlayer.idempotency.model.IdempotencyKey;
import com.pdl.reportlayer.idempotency.model.IdempotencyStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class IdempotencyServiceTest {

  @Mock
  private RedisTemplate<String, Object> redisTemplate;

  @Mock
  private ValueOperations<String, Object> valueOperations;

  @InjectMocks
  private IdempotencyService idempotencyService;

  private IdempotencyConfig config;

  @BeforeEach
  void setUp() {
    when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    config = IdempotencyConfig.builder()
        .ttl(Duration.ofHours(1))
        .lockTimeout(Duration.ofSeconds(30))
        .allowRetry(true)
        .maxRetries(3)
        .validateRequestBody(true)
        .build();
  }

  @Test
  void acquireLock_whenNoExistingKey_acquiresLockAndStoresInProgress() {
    when(valueOperations.get(anyString())).thenReturn(null);
    when(redisTemplate.execute(any(RedisScript.class), anyList(), any(), any()))
        .thenReturn(1L);

    IdempotencyKey result = idempotencyService.acquireLock(
        "key-1", "/api/pay", "POST", "{\"amount\":100}", "user-1", config);

    assertThat(result.getStatus()).isEqualTo(IdempotencyStatus.IN_PROGRESS);
    assertThat(result.getIdempotencyKey()).isEqualTo("key-1");
    verify(valueOperations).set(startsWith("idempotency:key-1"), any(IdempotencyKey.class),
        eq(config.getTtl().getSeconds()), eq(TimeUnit.SECONDS));
  }

  @Test
  void acquireLock_whenCompleted_replaysExistingKey() {
    IdempotencyKey existing = completedKey("key-1", "{\"amount\":100}");
    when(valueOperations.get(contains("key-1"))).thenReturn(existing);

    IdempotencyKey result = idempotencyService.acquireLock(
        "key-1", "/api/pay", "POST", "{\"amount\":100}", "user-1", config);

    assertThat(result.getStatus()).isEqualTo(IdempotencyStatus.COMPLETED);
    assertThat(result.getResponseStatus()).isEqualTo(200);
  }

  @Test
  void acquireLock_whenBodyMismatch_throws() {
    IdempotencyKey existing = completedKey("key-1", "{\"amount\":100}");
    when(valueOperations.get(contains("key-1"))).thenReturn(existing);

    assertThatThrownBy(() -> idempotencyService.acquireLock(
        "key-1", "/api/pay", "POST", "{\"amount\":200}", "user-1", config))
        .isInstanceOf(IdempotencyException.class)
        .hasMessageContaining("does not match");
  }

  @Test
  void acquireLock_whenLockNotAcquired_throwsConcurrentProcessing() {
    when(valueOperations.get(anyString())).thenReturn(null);
    when(redisTemplate.execute(any(RedisScript.class), anyList(), any(), any()))
        .thenReturn(0L);

    assertThatThrownBy(() -> idempotencyService.acquireLock(
        "key-2", "/api/pay", "POST", "{}", "user-1", config))
        .isInstanceOf(IdempotencyException.class)
        .hasMessageContaining("already being processed");
  }

  @Test
  void acquireLock_whenInProgressWithValidLock_throws() {
    IdempotencyKey existing = IdempotencyKey.builder()
        .idempotencyKey("key-3")
        .requestPath("/api/pay")
        .requestHash("abc")
        .status(IdempotencyStatus.IN_PROGRESS)
        .lockExpiresAt(Instant.now().plusSeconds(60))
        .retryCount(0)
        .build();
    when(valueOperations.get(contains("key-3"))).thenReturn(existing);

    IdempotencyConfig configWithoutBodyValidation = IdempotencyConfig.builder()
        .ttl(config.getTtl())
        .lockTimeout(config.getLockTimeout())
        .allowRetry(config.isAllowRetry())
        .maxRetries(config.getMaxRetries())
        .validateRequestBody(false)
        .build();

    assertThatThrownBy(() -> idempotencyService.acquireLock(
        "key-3", "/api/pay", "POST", null, "user-1", configWithoutBodyValidation))
        .isInstanceOf(IdempotencyException.class)
        .hasMessageContaining("currently being processed");
  }

  @Test
  void completeWithSuccess_updatesStatusAndReleasesLock() {
    IdempotencyKey existing = inProgressKey("key-4");
    when(valueOperations.get(contains("key-4"))).thenReturn(existing);

    idempotencyService.completeWithSuccess(
        "key-4", "/api/pay", 201, "{\"ok\":true}", Map.of("X-Test", "1"));

    ArgumentCaptor<IdempotencyKey> captor = ArgumentCaptor.forClass(IdempotencyKey.class);
    verify(valueOperations).set(contains("key-4"), captor.capture(), anyLong(), eq(TimeUnit.SECONDS));
    assertThat(captor.getValue().getStatus()).isEqualTo(IdempotencyStatus.COMPLETED);
    assertThat(captor.getValue().getResponseStatus()).isEqualTo(201);
    verify(redisTemplate).delete("idempotency:lock:key-4");
  }

  @Test
  void completeWithFailure_marksFailedAndReleasesLock() {
    IdempotencyKey existing = inProgressKey("key-5");
    when(valueOperations.get(contains("key-5"))).thenReturn(existing);

    idempotencyService.completeWithFailure("key-5", "/api/pay", "downstream error");

    ArgumentCaptor<IdempotencyKey> captor = ArgumentCaptor.forClass(IdempotencyKey.class);
    verify(valueOperations).set(contains("key-5"), captor.capture(), anyLong(), eq(TimeUnit.SECONDS));
    assertThat(captor.getValue().getStatus()).isEqualTo(IdempotencyStatus.FAILED);
    assertThat(captor.getValue().getErrorMessage()).isEqualTo("downstream error");
  }

  @Test
  void getIdempotencyKey_returnsNullWhenMissing() {
    when(valueOperations.get(anyString())).thenReturn(null);

    assertThat(idempotencyService.getIdempotencyKey("missing", "/api")).isNull();
  }

  @Test
  void cleanupExpiredKeys_doesNotThrow() {
    idempotencyService.cleanupExpiredKeys();
    verifyNoInteractions(valueOperations);
  }

  private static IdempotencyKey completedKey(String key, String body) {
    return IdempotencyKey.builder()
        .idempotencyKey(key)
        .requestPath("/api/pay")
        .requestHash(org.springframework.util.DigestUtils.md5DigestAsHex(
            body.getBytes(java.nio.charset.StandardCharsets.UTF_8)))
        .status(IdempotencyStatus.COMPLETED)
        .responseStatus(200)
        .responseBody("{\"ok\":true}")
        .expiresAt(Instant.now().plusSeconds(3600))
        .createdAt(Instant.now())
        .retryCount(0)
        .build();
  }

  private static IdempotencyKey inProgressKey(String key) {
    return IdempotencyKey.builder()
        .idempotencyKey(key)
        .requestPath("/api/pay")
        .status(IdempotencyStatus.IN_PROGRESS)
        .expiresAt(Instant.now().plusSeconds(3600))
        .createdAt(Instant.now())
        .retryCount(0)
        .build();
  }
}
