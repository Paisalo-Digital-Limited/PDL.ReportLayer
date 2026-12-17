package com.pdl.reportlayer.config;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

import java.io.IOException;
import java.io.InputStream;

/**
 * ICICI (and some other bank gateways) return {@code Content-Type: plaintext} with no slash.
 * Spring then throws {@code InvalidMediaTypeException} before the body can be read.
 */
public class InvalidMediaTypeSanitizingInterceptor implements ClientHttpRequestInterceptor {

    static final String FALLBACK_CONTENT_TYPE = "text/plain;charset=UTF-8";

    @Override
    public ClientHttpResponse intercept(
            HttpRequest request, byte[] body, ClientHttpRequestExecution execution) throws IOException {
        return new SanitizedClientHttpResponse(execution.execute(request, body));
    }

    static HttpHeaders sanitize(HttpHeaders source) {
        HttpHeaders copy = new HttpHeaders();
        copy.putAll(source);
        String contentType = copy.getFirst(HttpHeaders.CONTENT_TYPE);
        if (contentType != null && !contentType.contains("/")) {
            copy.set(HttpHeaders.CONTENT_TYPE, FALLBACK_CONTENT_TYPE);
        }
        return copy;
    }

    static final class SanitizedClientHttpResponse implements ClientHttpResponse {
        private final ClientHttpResponse delegate;
        private HttpHeaders sanitizedHeaders;

        SanitizedClientHttpResponse(ClientHttpResponse delegate) {
            this.delegate = delegate;
        }

        @Override
        public HttpHeaders getHeaders() {
            if (sanitizedHeaders == null) {
                sanitizedHeaders = sanitize(delegate.getHeaders());
            }
            return sanitizedHeaders;
        }

        @Override
        public InputStream getBody() throws IOException {
            return delegate.getBody();
        }

        @Override
        public HttpStatusCode getStatusCode() throws IOException {
            return delegate.getStatusCode();
        }

        @Override
        public String getStatusText() throws IOException {
            return delegate.getStatusText();
        }

        @Override
        public void close() {
            delegate.close();
        }
    }
}
