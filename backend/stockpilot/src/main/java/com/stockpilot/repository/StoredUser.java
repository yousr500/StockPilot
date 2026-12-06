package com.stockpilot.repository;

import java.util.Set;

public record StoredUser(
        long id,
        String username,
        String passwordHash,
        String firstName,
        String lastName,
        boolean active,
        boolean approved,
        Set<String> roleNames,
        Set<String> permissionCodes) {
}
