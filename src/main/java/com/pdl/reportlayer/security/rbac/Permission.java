package com.pdl.reportlayer.security.rbac;

public enum Permission {
    
    // User Management Permissions
    USER_CREATE("user:create"),
    USER_READ("user:read"),
    USER_UPDATE("user:update"),
    USER_DELETE("user:delete"),
    USER_LIST("user:list"),
    USER_ACTIVATE("user:activate"),
    USER_DEACTIVATE("user:deactivate"),
    USER_RESET_PASSWORD("user:reset-password"),
    
    // Role Management Permissions
    ROLE_CREATE("role:create"),
    ROLE_READ("role:read"),
    ROLE_UPDATE("role:update"),
    ROLE_DELETE("role:delete"),
    ROLE_LIST("role:list"),
    ROLE_ASSIGN("role:assign"),
    ROLE_REVOKE("role:revoke"),
    
    // Resource Permissions
    RESOURCE_CREATE("resource:create"),
    RESOURCE_READ("resource:read"),
    RESOURCE_UPDATE("resource:update"),
    RESOURCE_DELETE("resource:delete"),
    RESOURCE_LIST("resource:list"),
    RESOURCE_PUBLISH("resource:publish"),
    RESOURCE_ARCHIVE("resource:archive"),
    RESOURCE_EXPORT("resource:export"),
    RESOURCE_IMPORT("resource:import"),
    
    // System Administration
    SYSTEM_CONFIG_READ("system:config:read"),
    SYSTEM_CONFIG_UPDATE("system:config:update"),
    SYSTEM_LOGS_READ("system:logs:read"),
    SYSTEM_METRICS_READ("system:metrics:read"),
    SYSTEM_HEALTH_READ("system:health:read"),
    SYSTEM_CACHE_MANAGE("system:cache:manage"),
    SYSTEM_AUDIT_READ("system:audit:read"),
    SYSTEM_BACKUP_CREATE("system:backup:create"),
    SYSTEM_BACKUP_RESTORE("system:backup:restore"),
    
    // API Management
    API_KEY_CREATE("api:key:create"),
    API_KEY_READ("api:key:read"),
    API_KEY_UPDATE("api:key:update"),
    API_KEY_DELETE("api:key:delete"),
    API_KEY_LIST("api:key:list"),
    API_RATE_LIMIT_UPDATE("api:rate-limit:update"),
    
    // Report Permissions
    REPORT_CREATE("report:create"),
    REPORT_READ("report:read"),
    REPORT_EXPORT("report:export"),
    REPORT_SCHEDULE("report:schedule"),
    
    // Notification Permissions
    NOTIFICATION_SEND("notification:send"),
    NOTIFICATION_BROADCAST("notification:broadcast"),
    NOTIFICATION_TEMPLATE_MANAGE("notification:template:manage"),
    
    // Workflow Permissions
    WORKFLOW_CREATE("workflow:create"),
    WORKFLOW_APPROVE("workflow:approve"),
    WORKFLOW_REJECT("workflow:reject"),
    WORKFLOW_CANCEL("workflow:cancel"),
    
    // Data Permissions
    DATA_IMPORT("data:import"),
    DATA_EXPORT("data:export"),
    DATA_BULK_UPDATE("data:bulk-update"),
    DATA_BULK_DELETE("data:bulk-delete");
    
    private final String value;
    
    Permission(String value) {
        this.value = value;
    }
    
    public String getValue() {
        return value;
    }
    
    public static Permission fromValue(String value) {
        for (Permission permission : Permission.values()) {
            if (permission.value.equals(value)) {
                return permission;
            }
        }
        throw new IllegalArgumentException("Unknown permission: " + value);
    }
}