package com.pdl.reportlayer.security.auth0;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import java.security.Principal;

@Data
@RequiredArgsConstructor
public class Auth0Principal implements Principal {
    
    private final JwtClaims claims;
    
    @Override
    public String getName() {
        return claims.getSubject();
    }
    
    public String getEmail() {
        return claims.getEmail();
    }
    
    public boolean hasRole(String role) {
        return claims.hasRole(role);
    }
    
    public boolean hasPermission(String permission) {
        return claims.hasPermission(permission);
    }
}