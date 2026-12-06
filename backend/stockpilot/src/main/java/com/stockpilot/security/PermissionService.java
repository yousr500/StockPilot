package com.stockpilot.security;

import com.stockpilot.model.AuthenticatedUser;

public class PermissionService {
    public boolean hasPermission(AuthenticatedUser user, String permissionCode) {
        return user != null && user.permissionCodes().contains(permissionCode);
    }

    public void requirePermission(AuthenticatedUser user, String permissionCode) {
        if (!hasPermission(user, permissionCode)) {
            throw new AccessDeniedException("You do not have permission to perform this action.");
        }
    }
}
