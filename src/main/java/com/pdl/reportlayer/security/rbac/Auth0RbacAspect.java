package com.pdl.reportlayer.security.rbac;

import com.pdl.reportlayer.exception.SecurityException;
import com.pdl.reportlayer.logging.StructuredLogger;
import com.pdl.reportlayer.security.auth0.Auth0Principal;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Arrays;

@Aspect
@Component
@RequiredArgsConstructor
public class Auth0RbacAspect {
    
    private static final StructuredLogger log = StructuredLogger.getLogger(Auth0RbacAspect.class);
    
    @Before("@annotation(requiresRole)")
    public void checkRole(JoinPoint joinPoint, RequiresRole requiresRole) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        
        if (authentication == null || !authentication.isAuthenticated()) {
            log.withEvent("rbac_no_auth")
                .warn("RBAC check failed: No authentication found");
            throw SecurityException.authenticationFailed("Not authenticated");
        }
        
        if (!(authentication.getPrincipal() instanceof Auth0Principal)) {
            log.withEvent("rbac_invalid_principal")
                .warn("RBAC check failed: Invalid principal type");
            throw SecurityException.authenticationFailed("Invalid authentication");
        }
        
        Auth0Principal principal = (Auth0Principal) authentication.getPrincipal();
        String[] requiredRoles = requiresRole.value();
        boolean hasAccess = false;
        
        if (requiresRole.logical() == RequiresRole.Logical.AND) {
            hasAccess = Arrays.stream(requiredRoles)
                .allMatch(principal::hasRole);
        } else {
            hasAccess = Arrays.stream(requiredRoles)
                .anyMatch(principal::hasRole);
        }
        
        if (!hasAccess) {
            String requiredRolesStr = String.join(", ", requiredRoles);
            
            log.withEvent("rbac_role_denied")
                .with("requiredRoles", requiredRolesStr)
                .with("userRoles", principal.getClaims().getRoles())
                .with("method", getMethodName(joinPoint))
                .warn("RBAC check failed: Insufficient roles");
            
            throw SecurityException.insufficientPrivileges(requiredRolesStr);
        }
        
        log.withEvent("rbac_role_granted")
            .with("method", getMethodName(joinPoint))
            .with("user", principal.getName())
            .info("RBAC role check passed");
    }
    
    @Before("@annotation(requiresPermission)")
    public void checkPermission(JoinPoint joinPoint, RequiresPermission requiresPermission) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        
        if (authentication == null || !authentication.isAuthenticated()) {
            log.withEvent("rbac_no_auth")
                .warn("RBAC check failed: No authentication found");
            throw SecurityException.authenticationFailed("Not authenticated");
        }
        
        if (!(authentication.getPrincipal() instanceof Auth0Principal)) {
            log.withEvent("rbac_invalid_principal")
                .warn("RBAC check failed: Invalid principal type");
            throw SecurityException.authenticationFailed("Invalid authentication");
        }
        
        Auth0Principal principal = (Auth0Principal) authentication.getPrincipal();
        String[] requiredPermissions = requiresPermission.value();
        boolean hasAccess = false;
        
        if (requiresPermission.logical() == RequiresPermission.Logical.AND) {
            hasAccess = Arrays.stream(requiredPermissions)
                .allMatch(principal::hasPermission);
        } else {
            hasAccess = Arrays.stream(requiredPermissions)
                .anyMatch(principal::hasPermission);
        }
        
        if (!hasAccess) {
            String requiredPermissionsStr = String.join(", ", requiredPermissions);
            
            log.withEvent("rbac_permission_denied")
                .with("requiredPermissions", requiredPermissionsStr)
                .with("userPermissions", principal.getClaims().getPermissions())
                .with("method", getMethodName(joinPoint))
                .warn("RBAC check failed: Insufficient permissions");
            
            throw SecurityException.insufficientPrivileges("Permissions required: " + requiredPermissionsStr);
        }
        
        log.withEvent("rbac_permission_granted")
            .with("method", getMethodName(joinPoint))
            .with("user", principal.getName())
            .info("RBAC permission check passed");
    }
    
    @Before("@within(requiresRole) && !@annotation(com.pdl.reportlayer.security.rbac.RequiresRole)")
    public void checkClassLevelRole(JoinPoint joinPoint, RequiresRole requiresRole) {
        checkRole(joinPoint, requiresRole);
    }
    
    @Before("@within(requiresPermission) && !@annotation(com.pdl.reportlayer.security.rbac.RequiresPermission)")
    public void checkClassLevelPermission(JoinPoint joinPoint, RequiresPermission requiresPermission) {
        checkPermission(joinPoint, requiresPermission);
    }
    
    private String getMethodName(JoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        return method.getDeclaringClass().getSimpleName() + "." + method.getName();
    }
}