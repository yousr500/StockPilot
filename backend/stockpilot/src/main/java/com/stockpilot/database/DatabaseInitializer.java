package com.stockpilot.database;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

public class DatabaseInitializer {
    private static final List<Migration> MIGRATIONS = List.of(
            new Migration(1, "Create initial StockPilot tables", "/database/V1__core_schema.sql"),
            new Migration(2, "Seed authorization roles and permissions", "/database/V2__authorization_seed.sql"),
            new Migration(3, "Add registration approval and password recovery", "/database/V3__account_recovery.sql"));

    private final ConnectionProvider connectionProvider;
    private final TransactionManager transactionManager;

    public DatabaseInitializer(ConnectionProvider connectionProvider, TransactionManager transactionManager) {
        this.connectionProvider = connectionProvider;
        this.transactionManager = transactionManager;
    }

    public void initialize() throws SQLException {
        try (Connection connection = connectionProvider.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS schema_migrations (
                        version INT NOT NULL PRIMARY KEY,
                        description VARCHAR(200) NOT NULL,
                        installed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                    ) ENGINE=InnoDB
                    """);
        }

        for (Migration migration : MIGRATIONS) {
            if (!isApplied(migration.version())) {
                apply(migration);
            }
        }
    }

    private boolean isApplied(int version) throws SQLException {
        try (Connection connection = connectionProvider.getConnection();
             var statement = connection.prepareStatement(
                     "SELECT 1 FROM schema_migrations WHERE version = ?")) {
            statement.setInt(1, version);
            try (var results = statement.executeQuery()) {
                return results.next();
            }
        }
    }

    private void apply(Migration migration) throws SQLException {
        String script = readScript(migration.resource());
        transactionManager.execute(connection -> {
            try (Statement statement = connection.createStatement()) {
                for (String sql : script.split(";")) {
                    if (!sql.isBlank()) {
                        statement.execute(sql.trim());
                    }
                }
            }
            try (var statement = connection.prepareStatement(
                    "INSERT INTO schema_migrations (version, description) VALUES (?, ?)")) {
                statement.setInt(1, migration.version());
                statement.setString(2, migration.description());
                statement.executeUpdate();
            }
            return null;
        });
    }

    private String readScript(String resource) {
        try (InputStream input = DatabaseInitializer.class.getResourceAsStream(resource)) {
            if (input == null) {
                throw new DatabaseConfigurationException("A required database migration is missing.");
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new DatabaseConfigurationException("A database migration could not be read.", exception);
        }
    }

    private record Migration(int version, String description, String resource) {
    }
}
