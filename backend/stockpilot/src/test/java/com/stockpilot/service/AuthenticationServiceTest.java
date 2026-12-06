package com.stockpilot.service;

import com.stockpilot.model.AuthenticatedUser;
import com.stockpilot.repository.StoredUser;
import com.stockpilot.repository.UserRepository;
import com.stockpilot.security.PasswordHasher;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AuthenticationServiceTest {
    private static final char[] PASSWORD = "correct horse battery staple".toCharArray();

    @Test
    void authenticatesAnActiveUserAndLoadsItsRolesAndPermissions() {
        PasswordHasher hasher = new PasswordHasher();
        StoredUser storedUser = new StoredUser(9, "sam", hasher.hash(PASSWORD), "Sam", "Lee", true,
                Set.of("MANAGER"), Set.of("PRODUCT_VIEW", "WAREHOUSE_VIEW"));
        AuthenticationService service = serviceReturning(storedUser, hasher);

        AuthenticatedUser result = service.authenticate("sam", PASSWORD);

        assertEquals(9, result.id());
        assertEquals("Sam Lee", result.displayName());
        assertEquals(Set.of("MANAGER"), result.roleNames());
        assertEquals(Set.of("PRODUCT_VIEW", "WAREHOUSE_VIEW"), result.permissionCodes());
    }

    @Test
    void rejectsInactiveAccountsEvenWhenThePasswordMatches() {
        PasswordHasher hasher = new PasswordHasher();
        StoredUser storedUser = new StoredUser(9, "sam", hasher.hash(PASSWORD), "Sam", "Lee", false,
                Set.of("MANAGER"), Set.of("PRODUCT_VIEW"));
        AuthenticationService service = serviceReturning(storedUser, hasher);

        AuthenticationException exception = assertThrows(AuthenticationException.class,
                () -> service.authenticate("sam", PASSWORD));

        assertEquals("Username or password is incorrect.", exception.getMessage());
    }

    @Test
    void doesNotRevealWhetherAUsernameExists() {
        AuthenticationService service = serviceReturning(null, new PasswordHasher());

        AuthenticationException exception = assertThrows(AuthenticationException.class,
                () -> service.authenticate("unknown", "some password".toCharArray()));

        assertEquals("Username or password is incorrect.", exception.getMessage());
    }

    @Test
    void rejectsOversizedPasswordsBeforePasswordHashVerification() {
        AuthenticationService service = serviceReturning(null, new PasswordHasher());

        AuthenticationException exception = assertThrows(AuthenticationException.class,
                () -> service.authenticate("unknown", new char[129]));

        assertEquals("Username or password is incorrect.", exception.getMessage());
    }

    private AuthenticationService serviceReturning(StoredUser user, PasswordHasher hasher) {
        UserRepository repository = new UserRepository() {
            @Override
            public Optional<StoredUser> findByUsername(String username) {
                return Optional.ofNullable(user);
            }

            @Override
            public long countUsers() {
                return user == null ? 0 : 1;
            }

            @Override
            public long countUsers(Connection connection) {
                return user == null ? 0 : 1;
            }

            @Override
            public void lockAdministratorRole(Connection connection) {
            }

            @Override
            public long createAdministrator(Connection connection, AdministratorRegistration registration,
                                            String passwordHash) throws SQLException {
                throw new UnsupportedOperationException();
            }
        };
        return new AuthenticationService(null, repository, null, hasher);
    }
}
