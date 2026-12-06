package com.stockpilot.security;

import com.stockpilot.model.AuthenticatedUser;

import java.util.Optional;

public class SessionContext {
    private AuthenticatedUser currentUser;

    public void signIn(AuthenticatedUser user) {
        currentUser = user;
    }

    public Optional<AuthenticatedUser> currentUser() {
        return Optional.ofNullable(currentUser);
    }

    public boolean hasPermission(String permissionCode) {
        return currentUser != null && currentUser.permissionCodes().contains(permissionCode);
    }

    public void signOut() {
        currentUser = null;
    }
}
