package com.pdl.reportlayer.security.kong;

import com.pdl.reportlayer.common.Constants;
import com.pdl.reportlayer.exception.SecurityException;
import com.pdl.reportlayer.logging.StructuredLogger;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = Constants.ConfigKeys.KONG_ENABLED, havingValue = "true")
public class KongGatewayValidator {
    
    private static final StructuredLogger log = StructuredLogger.getLogger(KongGatewayValidator.class);
    
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    
    @Value("${" + Constants.ConfigKeys.KONG_GATEWAY_URL + "}/consumers/validate")
    private String kongValidationUrl;
    
    @Value("${" + Constants.ConfigKeys.KONG_HEADER_NAME + ":X-Kong-JWT}")
    private String kongHeaderName;
    
    @Cacheable(value = Constants.Cache.KONG_VALIDATION, key = "#token", unless = "#result == null")
    public KongValidationResult validateWithKong(String token, String kongJwtHeader) {
        try {
            log.withEvent(Constants.Logging.EVENT_DOUBLE_VERIFICATION_START)
                .with("hasKongHeader", kongJwtHeader != null)
                .info("Starting Kong Gateway validation");
            
            // First level: validate the JWT token from Kong header
            if (kongJwtHeader == null || kongJwtHeader.isEmpty()) {
                log.withEvent(Constants.Logging.EVENT_KONG_VALIDATION_FAILED)
                    .with("reason", "header_missing")
                    .warn("Kong JWT header is missing");
                return KongValidationResult.invalid("Kong JWT header missing");
            }
            
            // Parse Kong JWT to get consumer info
            KongConsumerInfo consumerInfo = parseKongJwt(kongJwtHeader);
            
            // Second level: validate consumer exists in Kong
            boolean consumerValid = validateConsumerInKong(consumerInfo.getConsumerId());
            
            if (!consumerValid) {
                log.withEvent("kong_consumer_invalid")
                    .with("consumerId", consumerInfo.getConsumerId())
                    .warn("Kong consumer validation failed");
                return KongValidationResult.invalid("Consumer not found in Kong");
            }
            
            // Third level: validate token association with consumer
            boolean tokenValid = validateTokenForConsumer(token, consumerInfo);
            
            if (!tokenValid) {
                log.withEvent("kong_token_mismatch")
                    .with("consumerId", consumerInfo.getConsumerId())
                    .warn("Token not associated with Kong consumer");
                return KongValidationResult.invalid("Token-consumer mismatch");
            }
            
            log.withEvent("kong_validation_success")
                .with("consumerId", consumerInfo.getConsumerId())
                .info("Kong Gateway validation successful");
            
            return KongValidationResult.valid(consumerInfo);
            
        } catch (Exception ex) {
            log.withEvent("kong_validation_error")
                .withError(ex)
                .error("Kong Gateway validation error");
            
            throw SecurityException.kongValidationFailed(ex.getMessage());
        }
    }
    
    private KongConsumerInfo parseKongJwt(String kongJwtHeader) {
        try {
            // Parse the Kong JWT header to extract consumer information
            // Kong typically adds consumer info in the JWT
            String[] parts = kongJwtHeader.split("\\.");
            if (parts.length != 3) {
                throw new IllegalArgumentException("Invalid Kong JWT format");
            }
            
            String payload = new String(java.util.Base64.getUrlDecoder().decode(parts[1]));
            JsonNode payloadNode = objectMapper.readTree(payload);
            
            return KongConsumerInfo.builder()
                .consumerId(payloadNode.get("sub").asText())
                .username(payloadNode.get("username").asText())
                .customId(payloadNode.has("custom_id") ? payloadNode.get("custom_id").asText() : null)
                .tags(payloadNode.has("tags") ? objectMapper.convertValue(payloadNode.get("tags"), Map.class) : new HashMap<>())
                .build();
            
        } catch (Exception ex) {
            log.withEvent("kong_jwt_parse_error")
                .withError(ex)
                .error("Failed to parse Kong JWT");
            throw SecurityException.kongValidationFailed("Invalid Kong JWT format");
        }
    }
    
    private boolean validateConsumerInKong(String consumerId) {
        try {
            String url = kongValidationUrl + "/" + consumerId;
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            
            ResponseEntity<String> response = restTemplate.exchange(
                url,
                HttpMethod.GET,
                new HttpEntity<>(headers),
                String.class
            );
            
            if (response.getStatusCode() == HttpStatus.OK) {
                JsonNode consumerNode = objectMapper.readTree(response.getBody());
                return consumerNode.has("id") && consumerNode.get("id").asText().equals(consumerId);
            }
            
            return false;
            
        } catch (Exception ex) {
            log.withEvent("kong_consumer_validation_error")
                .with("consumerId", consumerId)
                .withError(ex)
                .error("Failed to validate consumer in Kong");
            return false;
        }
    }
    
    private boolean validateTokenForConsumer(String token, KongConsumerInfo consumerInfo) {
        try {
            // Validate that the token is associated with the consumer
            // This could involve checking Kong's JWT credentials endpoint
            String url = kongValidationUrl + "/" + consumerInfo.getConsumerId() + "/jwt";
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(token);
            
            ResponseEntity<String> response = restTemplate.exchange(
                url,
                HttpMethod.GET,
                new HttpEntity<>(headers),
                String.class
            );
            
            if (response.getStatusCode() == HttpStatus.OK) {
                JsonNode credentialsNode = objectMapper.readTree(response.getBody());
                
                // Check if any of the JWT credentials match our token
                if (credentialsNode.has("data") && credentialsNode.get("data").isArray()) {
                    for (JsonNode credential : credentialsNode.get("data")) {
                        // Implement matching logic based on your Kong setup
                        // This is a simplified example
                        if (credential.has("key") || credential.has("secret")) {
                            return true;
                        }
                    }
                }
            }
            
            return false;
            
        } catch (Exception ex) {
            log.withEvent("kong_token_validation_error")
                .with("consumerId", consumerInfo.getConsumerId())
                .withError(ex)
                .error("Failed to validate token for consumer");
            return false;
        }
    }
    
    @Data
    @Builder
    public static class KongConsumerInfo {
        private String consumerId;
        private String username;
        private String customId;
        private Map<String, Object> tags;
    }
    
    @Data
    @Builder
    public static class KongValidationResult {
        private boolean valid;
        private String reason;
        private KongConsumerInfo consumerInfo;
        
        public boolean isValid() {
            return valid;
        }
        
        public static KongValidationResult valid(KongConsumerInfo consumerInfo) {
            return KongValidationResult.builder()
                .valid(true)
                .consumerInfo(consumerInfo)
                .build();
        }
        
        public static KongValidationResult invalid(String reason) {
            return KongValidationResult.builder()
                .valid(false)
                .reason(reason)
                .build();
        }
    }
}