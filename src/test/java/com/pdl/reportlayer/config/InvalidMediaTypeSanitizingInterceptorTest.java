package com.pdl.reportlayer.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.mock.http.client.MockClientHttpResponse;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

@DisplayName("InvalidMediaTypeSanitizingInterceptor")
class InvalidMediaTypeSanitizingInterceptorTest {

    @Test
    @DisplayName("rewrites Content-Type plaintext to text/plain so Spring can parse it")
    void sanitizesPlaintext() {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.CONTENT_TYPE, "plaintext");

        HttpHeaders sanitized = InvalidMediaTypeSanitizingInterceptor.sanitize(headers);

        assertThat(sanitized.getFirst(HttpHeaders.CONTENT_TYPE))
                .isEqualTo(InvalidMediaTypeSanitizingInterceptor.FALLBACK_CONTENT_TYPE);
        assertThatCode(sanitized::getContentType).doesNotThrowAnyException();
        assertThat(sanitized.getContentType().isCompatibleWith(MediaType.TEXT_PLAIN)).isTrue();
    }

    @Test
    @DisplayName("leaves valid Content-Type unchanged")
    void leavesValidContentType() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpHeaders sanitized = InvalidMediaTypeSanitizingInterceptor.sanitize(headers);

        assertThat(sanitized.getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
    }

    @Test
    @DisplayName("wrapped response getContentType does not throw for plaintext")
    void wrappedResponse() throws Exception {
        MockClientHttpResponse raw = new MockClientHttpResponse("ok".getBytes(StandardCharsets.UTF_8), HttpStatus.OK);
        raw.getHeaders().set(HttpHeaders.CONTENT_TYPE, "plaintext");

        ClientHttpResponse wrapped = new InvalidMediaTypeSanitizingInterceptor.SanitizedClientHttpResponse(raw);

        assertThatCode(() -> wrapped.getHeaders().getContentType()).doesNotThrowAnyException();
        assertThat(wrapped.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}
