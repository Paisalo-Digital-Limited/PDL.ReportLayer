package com.pdl.reportlayer.idempotency.exception;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IdempotencyExceptionTest {

  @Test
  void constructors_setMessageAndCause() {
    IdempotencyException withMessage = new IdempotencyException("duplicate request");
    assertThat(withMessage).hasMessage("duplicate request");

    RuntimeException cause = new RuntimeException("redis down");
    IdempotencyException withCause = new IdempotencyException("lock failed", cause);
    assertThat(withCause).hasMessage("lock failed");
    assertThat(withCause.getCause()).isSameAs(cause);
  }
}
