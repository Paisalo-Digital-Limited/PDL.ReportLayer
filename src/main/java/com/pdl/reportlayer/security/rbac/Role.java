package com.pdl.reportlayer.security.rbac;

import lombok.Getter;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.pdl.reportlayer.security.rbac.Permission.*;

@Getter
public enum Role {
    
    SUPER_ADMIN("ROLE_SUPER_ADMIN", 
        Stream.of(Permission.values()).collect(Collectors.toSet())),
    
    ADMIN("ROLE_ADMIN", Set.of(
        USER_CREATE, USER_READ, USER_UPDATE, USER_DELETE, USER_LIST,
        USER_ACTIVATE, USER_DEACTIVATE, USER_RESET_PASSWORD,
        ROLE_READ, ROLE_LIST, ROLE_ASSIGN, ROLE_REVOKE,
        RESOURCE_CREATE, RESOURCE_READ, RESOURCE_UPDATE, RESOURCE_DELETE, RESOURCE_LIST,
        RESOURCE_PUBLISH, RESOURCE_ARCHIVE, RESOURCE_EXPORT, RESOURCE_IMPORT,
        SYSTEM_CONFIG_READ, SYSTEM_LOGS_READ, SYSTEM_METRICS_READ, SYSTEM_HEALTH_READ,
        SYSTEM_CACHE_MANAGE, SYSTEM_AUDIT_READ,
        API_KEY_CREATE, API_KEY_READ, API_KEY_UPDATE, API_KEY_DELETE, API_KEY_LIST,
        REPORT_CREATE, REPORT_READ, REPORT_EXPORT, REPORT_SCHEDULE,
        NOTIFICATION_SEND, NOTIFICATION_BROADCAST,
        DATA_IMPORT, DATA_EXPORT, DATA_BULK_UPDATE
    )),
    
    MANAGER("ROLE_MANAGER", Set.of(
        USER_READ, USER_LIST, USER_ACTIVATE, USER_DEACTIVATE,
        ROLE_READ, ROLE_LIST,
        RESOURCE_CREATE, RESOURCE_READ, RESOURCE_UPDATE, RESOURCE_LIST,
        RESOURCE_PUBLISH, RESOURCE_ARCHIVE, RESOURCE_EXPORT,
        SYSTEM_METRICS_READ, SYSTEM_HEALTH_READ,
        REPORT_CREATE, REPORT_READ, REPORT_EXPORT,
        NOTIFICATION_SEND,
        WORKFLOW_CREATE, WORKFLOW_APPROVE, WORKFLOW_REJECT,
        DATA_EXPORT
    )),
    
    OPERATOR("ROLE_OPERATOR", Set.of(
        USER_READ, USER_LIST,
        RESOURCE_READ, RESOURCE_UPDATE, RESOURCE_LIST,
        SYSTEM_HEALTH_READ,
        REPORT_READ,
        WORKFLOW_CREATE,
        DATA_EXPORT
    )),
    
    USER("ROLE_USER", Set.of(
        USER_READ,
        RESOURCE_READ, RESOURCE_LIST,
        REPORT_READ
    )),
    
    VIEWER("ROLE_VIEWER", Set.of(
        RESOURCE_READ, RESOURCE_LIST,
        REPORT_READ,
        SYSTEM_HEALTH_READ
    )),
    
    API_CLIENT("ROLE_API_CLIENT", Set.of(
        RESOURCE_READ, RESOURCE_LIST,
        API_KEY_READ
    )),
    
    SERVICE_ACCOUNT("ROLE_SERVICE_ACCOUNT", Set.of(
        RESOURCE_READ, RESOURCE_LIST, RESOURCE_CREATE, RESOURCE_UPDATE,
        API_KEY_READ,
        DATA_IMPORT, DATA_EXPORT,
        SYSTEM_METRICS_READ, SYSTEM_HEALTH_READ
    ));
    
    private final String name;
    private final Set<Permission> permissions;
    
    public String getName() {
        return name;
    }
    
    public Set<Permission> getPermissions() {
        return permissions;
    }
    
    Role(String name, Set<Permission> permissions) {
        this.name = name;
        this.permissions = permissions;
    }
    
    public boolean hasPermission(Permission permission) {
        return permissions.contains(permission);
    }
    
    public boolean hasPermission(String permission) {
        try {
            return hasPermission(Permission.fromValue(permission));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
    
    public static Role fromName(String name) {
        for (Role role : values()) {
            if (role.name.equals(name)) {
                return role;
            }
        }
        throw new IllegalArgumentException("Unknown role: " + name);
    }
}