package com.pdl.reportlayer.idempotency.model;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class IdempotencyModelTest {

  @Test
  void idempotencyKey_lockAndExpiryHelpers() {
    IdempotencyKey validLock = IdempotencyKey.builder()
        .status(IdempotencyStatus.IN_PROGRESS)
        .lockExpiresAt(Instant.now().plusSeconds(30))
        .expiresAt(Instant.now().plusSeconds(3600))
        .build();

    assertThat(validLock.isLockValid()).isTrue();
    assertThat(validLock.isExpired()).isFalse();
    assertThat(validLock.isInProgress()).isTrue();
    assertThat(validLock.isComplete()).isFalse();

    IdempotencyKey expired = IdempotencyKey.builder()
        .status(IdempotencyStatus.COMPLETED)
        .expiresAt(Instant.now().minusSeconds(1))
        .build();

    assertThat(expired.isExpired()).isTrue();
    assertThat(expired.isComplete()).isTrue();
    assertThat(expired.isInProgress()).isFalse();
  }

  @Test
  void idempotencyConfig_hasSensibleDefaults() {
    IdempotencyConfig config = IdempotencyConfig.builder().build();

    assertThat(config.isEnabled()).isTrue();
    assertThat(config.getTtl()).isEqualTo(Duration.ofHours(24));
    assertThat(config.getLockTimeout()).isEqualTo(Duration.ofSeconds(30));
    assertThat(config.getMaxRetries()).isEqualTo(3);
    assertThat(config.getKeyHeader()).isEqualTo("Idempotency-Key");
  }

  @Test
  void idempotencyStatus_valuesExist() {
    assertThat(IdempotencyStatus.values())
        .containsExactlyInAnyOrder(
            IdempotencyStatus.PENDING,
            IdempotencyStatus.IN_PROGRESS,
            IdempotencyStatus.COMPLETED,
            IdempotencyStatus.FAILED,
            IdempotencyStatus.EXPIRED);
  }
}
