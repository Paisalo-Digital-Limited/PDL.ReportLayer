package com.pdl.reportlayer.security.rbac;

import com.pdl.reportlayer.exception.SecurityException;
import com.pdl.reportlayer.logging.StructuredLogger;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

@Aspect
@Component
@RequiredArgsConstructor
public class RbacAuthorizationAspect {
    
    private static final StructuredLogger log = StructuredLogger.getLogger(RbacAuthorizationAspect.class);
    
    @Before("@annotation(requiresRole)")
    public void checkRole(JoinPoint joinPoint, RequiresRole requiresRole) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        
        if (authentication == null || !authentication.isAuthenticated()) {
            log.withEvent("authorization_failed_no_auth")
                .warn("Authorization failed: No authentication found");
            throw SecurityException.authenticationFailed("Not authenticated");
        }
        
        Set<String> userRoles = getUserRoles(authentication);
        String[] requiredRoles = requiresRole.value();
        boolean hasAccess = false;

        if (requiresRole.logical() == RequiresRole.Logical.AND) {
            hasAccess = Arrays.stream(requiredRoles)
                .allMatch(userRoles::contains);
        } else {
            hasAccess = Arrays.stream(requiredRoles)
                .anyMatch(userRoles::contains);
        }

        if (!hasAccess) {
            String requiredRolesStr = String.join(", ", requiredRoles);
            
            log.withEvent("authorization_failed_role")
                .with("requiredRoles", requiredRolesStr)
                .with("userRoles", userRoles)
                .with("method", getMethodName(joinPoint))
                .warn("Authorization failed: Insufficient roles");
            
            throw SecurityException.insufficientPrivileges(requiredRolesStr);
        }
        
        log.withEvent("authorization_success_role")
            .with("method", getMethodName(joinPoint))
            .with("user", authentication.getName())
            .info("Role-based authorization successful");
    }
    
    @Before("@annotation(requiresPermission)")
    public void checkPermission(JoinPoint joinPoint, RequiresPermission requiresPermission) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        
        if (authentication == null || !authentication.isAuthenticated()) {
            log.withEvent("authorization_failed_no_auth")
                .warn("Authorization failed: No authentication found");
            throw SecurityException.authenticationFailed("Not authenticated");
        }
        
        Set<String> userPermissions = getUserPermissions(authentication);
        String[] requiredPermissions = requiresPermission.value();
        boolean hasAccess = false;

        if (requiresPermission.logical() == RequiresPermission.Logical.AND) {
            hasAccess = Arrays.stream(requiredPermissions)
                .allMatch(userPermissions::contains);
        } else {
            hasAccess = Arrays.stream(requiredPermissions)
                .anyMatch(userPermissions::contains);
        }

        if (!hasAccess) {
            String requiredPermissionsStr = String.join(", ", requiredPermissions);
            
            log.withEvent("authorization_failed_permission")
                .with("requiredPermissions", requiredPermissionsStr)
                .with("method", getMethodName(joinPoint))
                .warn("Authorization failed: Insufficient permissions");
            
            throw SecurityException.insufficientPrivileges("Permissions required: " + requiredPermissionsStr);
        }
        
        log.withEvent("authorization_success_permission")
            .with("method", getMethodName(joinPoint))
            .with("user", authentication.getName())
            .info("Permission-based authorization successful");
    }
    
    @Before("@within(requiresRole) && !@annotation(com.pdl.reportlayer.security.rbac.RequiresRole)")
    public void checkClassLevelRole(JoinPoint joinPoint, RequiresRole requiresRole) {
        checkRole(joinPoint, requiresRole);
    }
    
    @Before("@within(requiresPermission) && !@annotation(com.pdl.reportlayer.security.rbac.RequiresPermission)")
    public void checkClassLevelPermission(JoinPoint joinPoint, RequiresPermission requiresPermission) {
        checkPermission(joinPoint, requiresPermission);
    }
    
    private Set<String> getUserRoles(Authentication authentication) {
        Collection<? extends GrantedAuthority> authorities = authentication.getAuthorities();
        return authorities.stream()
            .map(GrantedAuthority::getAuthority)
            .collect(Collectors.toSet());
    }
    
    private Set<String> getUserPermissions(Authentication authentication) {
        Set<String> userRoles = getUserRoles(authentication);

        return userRoles.stream()
            .flatMap(roleName -> {
                try {
                    Role role = Role.fromName(roleName);
                    return role.getPermissions().stream()
                        .map(Permission::getValue);
                } catch (IllegalArgumentException e) {
                    log.withEvent("unknown_role")
                        .with("role", roleName)
                        .warn("Unknown role encountered");
                    return java.util.stream.Stream.empty();
                }
            })
            .collect(Collectors.toSet());
    }
    
    private String getMethodName(JoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        return method.getDeclaringClass().getSimpleName() + "." + method.getName();
    }
}