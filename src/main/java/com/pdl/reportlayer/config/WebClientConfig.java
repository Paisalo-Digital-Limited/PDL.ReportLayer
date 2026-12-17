package com.pdl.reportlayer.config;

import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

import org.springframework.context.annotation.Primary;


/**
 * Configuration for HTTP clients (RestTemplate).
 * Provides configured RestTemplate beans for external API calls.
 */

//TODO: Update the Template to throw relevant exception other for successful response code HTTP
@Primary
@Configuration
public class WebClientConfig {

    /**
     * RestTemplate bean for general-purpose HTTP requests.
     * Configured with timeouts and buffering for request/response logging.
     */
    @Bean
    public RestTemplate restTemplate(RestTemplateBuilder builder) {
        RestTemplate restTemplate = builder
            .setConnectTimeout(Duration.ofSeconds(10))
            .setReadTimeout(Duration.ofSeconds(30))
            .requestFactory(() -> new BufferingClientHttpRequestFactory(
                new SimpleClientHttpRequestFactory()))
            .additionalInterceptors(new InvalidMediaTypeSanitizingInterceptor())
            .build();
        if (restTemplate.getInterceptors().stream()
                .noneMatch(InvalidMediaTypeSanitizingInterceptor.class::isInstance)) {
            restTemplate.getInterceptors().add(new InvalidMediaTypeSanitizingInterceptor());
        }
        return restTemplate;
    }

    /**
     * RestTemplate builder for creating customized RestTemplate instances.
     * Can be autowired for creating specialized RestTemplate instances.
     */
    @Bean
    public RestTemplateBuilder restTemplateBuilder() {
        return new RestTemplateBuilder();
    }
}
