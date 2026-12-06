package com.stockpilot.database;

import com.stockpilot.model.AuthenticatedUser;
import com.stockpilot.repository.JdbcUserRepository;
import com.stockpilot.repository.UserRepository;
import com.stockpilot.security.PasswordHasher;
import com.stockpilot.service.AuthenticationException;
import com.stockpilot.service.AuthenticationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.Assumptions;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfSystemProperty(named = "stockpilot.db.integration", matches = "true")
class DatabaseInitializerIntegrationTest {
    private ConnectionProvider connectionProvider;
    private TransactionManager transactionManager;
    private JdbcUserRepository userRepository;
    private AuthenticationService authenticationService;

    @BeforeEach
    void initializeDatabase() throws SQLException {
        DatabaseConfig config = DatabaseConfig.load();
        connectionProvider = new DriverManagerConnectionProvider(config);
        transactionManager = new TransactionManager(connectionProvider);
        userRepository = new JdbcUserRepository(connectionProvider);
        DatabaseInitializer databaseInitializer = new DatabaseInitializer(connectionProvider, transactionManager);
        databaseInitializer.initialize();
        databaseInitializer.initialize();
        authenticationService = new AuthenticationService(
                databaseInitializer, userRepository, transactionManager, new PasswordHasher());
    }

    @Test
    void migrationsAreRepeatableAndSeedTheAuthorizationCatalog() throws SQLException {
        try (Connection connection = connectionProvider.getConnection();
             Statement statement = connection.createStatement()) {
            try (var result = statement.executeQuery("SELECT COUNT(*) FROM schema_migrations")) {
                result.next();
                assertEquals(3, result.getInt(1));
            }
            try (var result = statement.executeQuery("SELECT COUNT(*) FROM roles")) {
                result.next();
                assertEquals(4, result.getInt(1));
            }
            try (var result = statement.executeQuery("SELECT COUNT(*) FROM permissions")) {
                result.next();
                assertTrue(result.getInt(1) >= 30);
            }
        }
    }

    @Test
    void firstAdministratorCanSignInAndInactiveAccountsAreRejected() throws SQLException {
        Assumptions.assumeTrue(userRepository.countUsers() == 0,
                "First administrator setup is only available in an empty database.");
        String username = "integration-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        char[] password = "integration-only-password-742".toCharArray();
        AuthenticatedUser administrator = authenticationService.createFirstAdministrator(
                username, "Integration", "Administrator", "integration@example.invalid", password);

        try {
            AuthenticatedUser signedInUser = authenticationService.authenticate(username, password);
            assertEquals(administrator.id(), signedInUser.id());
            assertTrue(signedInUser.roleNames().contains("ADMIN"));
            assertTrue(signedInUser.permissionCodes().contains("PRODUCT_CREATE"));

            try (Connection connection = connectionProvider.getConnection();
                 PreparedStatement statement = connection.prepareStatement(
                         "UPDATE users SET active = FALSE WHERE id = ?")) {
                statement.setLong(1, administrator.id());
                assertEquals(1, statement.executeUpdate());
            }
            assertThrows(AuthenticationException.class,
                    () -> authenticationService.authenticate(username, password));
        } finally {
            transactionManager.execute(connection -> {
                try (PreparedStatement roles = connection.prepareStatement(
                        "DELETE FROM user_roles WHERE user_id = ?")) {
                    roles.setLong(1, administrator.id());
                    roles.executeUpdate();
                }
                try (PreparedStatement user = connection.prepareStatement("DELETE FROM users WHERE id = ?")) {
                    user.setLong(1, administrator.id());
                    user.executeUpdate();
                }
                return null;
            });
        }
    }

    @Test
    void databaseEnforcesUniqueProductSkuAndCategoryForeignKey() throws SQLException {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        long categoryId;
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO categories (name, active) VALUES (?, TRUE)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, "Integration " + suffix);
            statement.executeUpdate();
            try (var keys = statement.getGeneratedKeys()) {
                keys.next();
                categoryId = keys.getLong(1);
            }
        }

        long productId = 0;
        String sku = "IT-" + suffix;
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     INSERT INTO products (sku, name, category_id, sale_price, active)
                     VALUES (?, ?, ?, 1.000, TRUE)
                     """, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, sku);
            statement.setString(2, "Integration " + suffix);
            statement.setLong(3, categoryId);
            statement.executeUpdate();
            try (var keys = statement.getGeneratedKeys()) {
                keys.next();
                productId = keys.getLong(1);
            }
        }

        try {
            try (Connection connection = connectionProvider.getConnection();
                 PreparedStatement duplicateSku = connection.prepareStatement("""
                         INSERT INTO products (sku, name, category_id, sale_price, active)
                         VALUES (?, ?, ?, 1.000, TRUE)
                         """)) {
                duplicateSku.setString(1, sku);
                duplicateSku.setString(2, "Duplicate " + suffix);
                duplicateSku.setLong(3, categoryId);
                assertThrows(SQLException.class, duplicateSku::executeUpdate);
            }

            try (Connection connection = connectionProvider.getConnection();
                 PreparedStatement invalidCategory = connection.prepareStatement("""
                         INSERT INTO products (sku, name, category_id, sale_price, active)
                         VALUES (?, ?, ?, 1.000, TRUE)
                         """)) {
                invalidCategory.setString(1, "FK-" + suffix);
                invalidCategory.setString(2, "Invalid category " + suffix);
                invalidCategory.setLong(3, Long.MAX_VALUE);
                assertThrows(SQLException.class, invalidCategory::executeUpdate);
            }
        } finally {
            try (Connection connection = connectionProvider.getConnection()) {
                if (productId != 0) {
                    try (PreparedStatement statement = connection.prepareStatement(
                            "DELETE FROM products WHERE id = ?")) {
                        statement.setLong(1, productId);
                        statement.executeUpdate();
                    }
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "DELETE FROM categories WHERE id = ?")) {
                    statement.setLong(1, categoryId);
                    statement.executeUpdate();
                }
            }
        }
    }
}
