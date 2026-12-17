package com.pdl.reportlayer.security.auth0;

import lombok.Data;
import java.util.Date;
import java.util.Map;
import java.util.Set;

@Data
public class JwtClaims {
    private String subject; // Auth0 user ID
    private String email;
    private Set<String> roles;
    private Set<String> permissions;
    private String jti; // JWT ID
    private Date issuedAt;
    private Date expiration;
    private Map<String, Object> metadata;
    
    public boolean hasRole(String role) {
        return roles != null && roles.contains(role);
    }
    
    public boolean hasPermission(String permission) {
        return permissions != null && permissions.contains(permission);
    }
    
    public boolean hasAnyRole(String... rolesToCheck) {
        if (roles == null) return false;
        for (String role : rolesToCheck) {
            if (roles.contains(role)) return true;
        }
        return false;
    }
    
    public boolean hasAllRoles(String... rolesToCheck) {
        if (roles == null) return false;
        for (String role : rolesToCheck) {
            if (!roles.contains(role)) return false;
        }
        return true;
    }
    
    public boolean hasAnyPermission(String... permissionsToCheck) {
        if (permissions == null) return false;
        for (String permission : permissionsToCheck) {
            if (permissions.contains(permission)) return true;
        }
        return false;
    }
    
    public boolean hasAllPermissions(String... permissionsToCheck) {
        if (permissions == null) return false;
        for (String permission : permissionsToCheck) {
            if (!permissions.contains(permission)) return false;
        }
        return true;
    }
}