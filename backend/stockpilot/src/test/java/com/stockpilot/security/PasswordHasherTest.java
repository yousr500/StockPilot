package com.stockpilot.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {
    private final PasswordHasher passwordHasher = new PasswordHasher();

    @Test
    void hashesUseUniqueSaltsAndVerifyOnlyTheOriginalPassword() {
        char[] password = "correct horse battery staple".toCharArray();

        String firstHash = passwordHasher.hash(password);
        String secondHash = passwordHasher.hash(password);

        assertNotEquals(firstHash, secondHash);
        assertTrue(passwordHasher.verify(password, firstHash));
        assertFalse(passwordHasher.verify("different password".toCharArray(), firstHash));
    }

    @Test
    void rejectsMalformedHashes() {
        assertFalse(passwordHasher.verify("password".toCharArray(), "not-a-password-hash"));
    }
}
