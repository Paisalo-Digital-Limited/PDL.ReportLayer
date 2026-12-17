package com.pdl.reportlayer.security.auth0;

import com.pdl.reportlayer.exception.SecurityException;
import com.pdl.reportlayer.logging.StructuredLogger;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.*;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.math.BigInteger;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.RSAPublicKeySpec;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class Auth0JwtValidator {
    
    private static final StructuredLogger log = StructuredLogger.getLogger(Auth0JwtValidator.class);
    private final Auth0Properties auth0Properties;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    
    private final Map<String, PublicKey> keyCache = new ConcurrentHashMap<>();
    private volatile long lastKeyRefresh = 0;
    private static final long KEY_REFRESH_INTERVAL = 3600000; // 1 hour
    
    public JwtClaims validateToken(String token) {
        try {
            // Parse JWT header to get key ID
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                throw SecurityException.invalidToken();
            }
            
            String headerJson = new String(Base64.getUrlDecoder().decode(parts[0]));
            Map<String, Object> header = objectMapper.readValue(headerJson, Map.class);
            String keyId = (String) header.get("kid");
            
            if (keyId == null) {
                throw SecurityException.invalidToken();
            }
            
            // Get public key for verification
            PublicKey publicKey = getPublicKey(keyId);
            
            // Validate token
            Claims claims = Jwts.parser()
                .verifyWith(publicKey)
                .requireIssuer(auth0Properties.getIssuer())
                .requireAudience(auth0Properties.getAudience())
                .clockSkewSeconds(auth0Properties.getValidation().getClockSkewSeconds())
                .build()
                .parseSignedClaims(token)
                .getPayload();
            
            // Extract custom claims
            JwtClaims jwtClaims = new JwtClaims();
            jwtClaims.setSubject(claims.getSubject());
            jwtClaims.setEmail((String) claims.get("email"));
            jwtClaims.setRoles(extractRoles(claims));
            jwtClaims.setPermissions(extractPermissions(claims));
            jwtClaims.setJti(claims.getId());
            jwtClaims.setIssuedAt(claims.getIssuedAt());
            jwtClaims.setExpiration(claims.getExpiration());
            jwtClaims.setMetadata(extractMetadata(claims));
            
            log.withEvent("jwt_validated")
                .with("subject", jwtClaims.getSubject())
                .with("roles", jwtClaims.getRoles())
                .info("JWT token validated successfully");
            
            return jwtClaims;
            
        } catch (ExpiredJwtException ex) {
            log.withEvent("jwt_expired")
                .error("JWT token expired");
            throw SecurityException.sessionExpired();
        } catch (JwtException ex) {
            log.withEvent("jwt_invalid")
                .withError(ex)
                .error("JWT validation failed");
            throw SecurityException.invalidToken();
        } catch (Exception ex) {
            log.withEvent("jwt_validation_error")
                .withError(ex)
                .error("Unexpected error during JWT validation");
            throw SecurityException.authenticationFailed("Token validation failed");
        }
    }
    
    @Cacheable(value = "jwks", key = "#keyId", unless = "#result == null")
    private PublicKey getPublicKey(String keyId) {
        // Check cache
        PublicKey cached = keyCache.get(keyId);
        if (cached != null && System.currentTimeMillis() - lastKeyRefresh < KEY_REFRESH_INTERVAL) {
            return cached;
        }
        
        try {
            // Fetch JWKS from Auth0
            String jwksUri = auth0Properties.getJwksUri();
            ResponseEntity<Map> response = restTemplate.getForEntity(jwksUri, Map.class);
            Map<String, Object> jwks = response.getBody();
            
            if (jwks == null || !jwks.containsKey("keys")) {
                throw new RuntimeException("Invalid JWKS response");
            }
            
            List<Map<String, Object>> keys = (List<Map<String, Object>>) jwks.get("keys");
            
            for (Map<String, Object> key : keys) {
                if (keyId.equals(key.get("kid"))) {
                    PublicKey publicKey = createPublicKey(key);
                    keyCache.put(keyId, publicKey);
                    lastKeyRefresh = System.currentTimeMillis();
                    return publicKey;
                }
            }
            
            throw new RuntimeException("Key not found: " + keyId);
            
        } catch (Exception ex) {
            log.withEvent("jwks_fetch_error")
                .withError(ex)
                .error("Failed to fetch JWKS");
            throw new RuntimeException("Failed to get public key", ex);
        }
    }
    
    private PublicKey createPublicKey(Map<String, Object> jwk) throws Exception {
        byte[] nBytes = Base64.getUrlDecoder().decode((String) jwk.get("n"));
        byte[] eBytes = Base64.getUrlDecoder().decode((String) jwk.get("e"));
        
        BigInteger modulus = new BigInteger(1, nBytes);
        BigInteger publicExponent = new BigInteger(1, eBytes);
        
        RSAPublicKeySpec spec = new RSAPublicKeySpec(modulus, publicExponent);
        KeyFactory keyFactory = KeyFactory.getInstance("RSA");
        return keyFactory.generatePublic(spec);
    }
    
    private Set<String> extractRoles(Claims claims) {
        Set<String> roles = new HashSet<>();
        
        // Check namespace claims (Auth0 custom claims)
        if (auth0Properties.getRolesClaim() != null && !auth0Properties.getRolesClaim().isBlank()) {
            Object namespacedRoles = claims.get(auth0Properties.getRolesClaim());
            if (namespacedRoles instanceof List) {
                ((List<?>) namespacedRoles).forEach(role -> roles.add(role.toString()));
            }
        }
        
        // Check standard roles claim
        Object standardRoles = claims.get("roles");
        if (standardRoles instanceof List) {
            ((List<?>) standardRoles).forEach(role -> roles.add(role.toString()));
        }
        
        return roles;
    }
    
    private Set<String> extractPermissions(Claims claims) {
        Set<String> permissions = new HashSet<>();
        
        // Auth0 permissions
        Object auth0Permissions = claims.get("permissions");
        if (auth0Permissions instanceof List) {
            ((List<?>) auth0Permissions).forEach(perm -> permissions.add(perm.toString()));
        }
        
        // Scopes
        Object scope = claims.get("scope");
        if (scope instanceof String) {
            String[] scopes = ((String) scope).split(" ");
            permissions.addAll(Arrays.asList(scopes));
        }
        
        return permissions;
    }
    
    private Map<String, Object> extractMetadata(Claims claims) {
        Map<String, Object> metadata = new HashMap<>();
        
        // Add useful metadata
        metadata.put("auth0_user_id", claims.get("sub"));
        metadata.put("email_verified", claims.get("email_verified"));
        metadata.put("name", claims.get("name"));
        metadata.put("picture", claims.get("picture"));
        metadata.put("org_id", claims.get("org_id"));
        
        return metadata;
    }
}