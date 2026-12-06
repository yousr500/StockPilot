package com.stockpilot.security;

import com.stockpilot.model.AuthenticatedUser;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PermissionServiceTest {
    private final PermissionService permissionService = new PermissionService();

    @Test
    void grantsOnlyPermissionsPresentInTheAuthenticatedSession() {
        AuthenticatedUser user = new AuthenticatedUser(1, "manager", "Alex", "Morgan",
                Set.of("MANAGER"), Set.of("PRODUCT_VIEW"));

        assertTrue(permissionService.hasPermission(user, "PRODUCT_VIEW"));
        assertFalse(permissionService.hasPermission(user, "PRODUCT_DEACTIVATE"));
        assertFalse(permissionService.hasPermission(null, "PRODUCT_VIEW"));
        assertDoesNotThrow(() -> permissionService.requirePermission(user, "PRODUCT_VIEW"));
        assertThrows(AccessDeniedException.class,
                () -> permissionService.requirePermission(user, "PRODUCT_DEACTIVATE"));
    }
}
