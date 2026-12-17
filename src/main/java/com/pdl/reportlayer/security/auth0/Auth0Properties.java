package com.pdl.reportlayer.security.auth0;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "auth0")
public class Auth0Properties {
    
    private String domain;
    private String audience;
    private String issuer;
    private String jwksUri;
    private String clientId;
    private String clientSecret;
    private String managementApiAudience;
    private boolean m2mEnabled = false;
    /** Auth0 custom claim URI for roles, e.g. https://api.nbfc.dev/roles */
    private String rolesClaim;
    private CacheConfig cache = new CacheConfig();
    private ValidationConfig validation = new ValidationConfig();
    /** Caller credentials that must be verified before issuing an Auth0 token. */
    private Credentials credentials = new Credentials();

    @Data
    public static class Credentials {
        private String username;
        private String password;
        private String apiKey;
    }

    @Data
    public static class CacheConfig {
        private boolean enabled = true;
        private long ttlSeconds = 300; // 5 minutes
        private long maxSize = 1000;
    }
    
    @Data
    public static class ValidationConfig {
        private boolean validateIssuer = true;
        private boolean validateAudience = true;
        private boolean validateExpiry = true;
        private boolean requireHttps = true;
        private long clockSkewSeconds = 60;
    }
    
    public String getJwksUri() {
        if (jwksUri != null) {
            return jwksUri;
        }
        return String.format("https://%s/.well-known/jwks.json", domain);
    }
    
    public String getIssuer() {
        if (issuer != null) {
            return issuer;
        }
        return String.format("https://%s/", domain);
    }
}