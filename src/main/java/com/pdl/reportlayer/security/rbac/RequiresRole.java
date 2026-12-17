package com.pdl.reportlayer.security.rbac;

import java.lang.annotation.*;

/**
 * Annotation for role-based access control using Auth0 roles.
 * Roles should match the roles configured in Auth0.
 * 
 * Example usage:
 * @RequiresRole("admin")
 * @RequiresRole({"admin", "moderator"}) // OR logic by default
 * @RequiresRole(value = {"admin", "user"}, logical = Logical.AND) // Requires both roles
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequiresRole {
    
    /**
     * The required roles. These should match Auth0 role names.
     */
    String[] value();
    
    /**
     * Logical operation for multiple roles.
     */
    Logical logical() default Logical.OR;
    
    enum Logical {
        AND,
        OR
    }
}