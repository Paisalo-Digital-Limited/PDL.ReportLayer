package com.pdl.reportlayer.security.rbac;

import java.lang.annotation.*;

/**
 * Annotation for permission-based access control using Auth0 permissions.
 * Permissions should match the permissions/scopes configured in Auth0.
 * 
 * Example usage:
 * @RequiresPermission("read:users")
 * @RequiresPermission({"read:users", "write:users"}) // OR logic by default
 * @RequiresPermission(value = {"read:users", "admin:all"}, logical = Logical.AND)
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequiresPermission {
    
    /**
     * The required permissions. These should match Auth0 permission/scope names.
     */
    String[] value();
    
    /**
     * Logical operation for multiple permissions.
     */
    Logical logical() default Logical.OR;
    
    enum Logical {
        AND,
        OR
    }
}