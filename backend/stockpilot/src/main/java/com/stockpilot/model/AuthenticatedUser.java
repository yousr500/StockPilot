package com.stockpilot.model;

import java.util.Set;

public record AuthenticatedUser(
        long id,
        String username,
        String firstName,
        String lastName,
        Set<String> roleNames,
        Set<String> permissionCodes) {
    public AuthenticatedUser {
        roleNames = Set.copyOf(roleNames);
        permissionCodes = Set.copyOf(permissionCodes);
    }

    public String displayName() {
        return (firstName + " " + lastName).trim();
    }
}
