package com.stockpilot.database;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public record DatabaseConfig(String url, String username, String password) {
    public static DatabaseConfig load() {
        Properties localProperties = new Properties();
        Path localConfig = Path.of("config", "application-local.properties");
        if (Files.isRegularFile(localConfig)) {
            try (InputStream input = Files.newInputStream(localConfig)) {
                localProperties.load(input);
            } catch (IOException exception) {
                throw new DatabaseConfigurationException(
                        "Unable to read config/application-local.properties.", exception);
            }
        }

        String url = setting("STOCKPILOT_DB_URL", "stockpilot.db.url", localProperties);
        String username = setting("STOCKPILOT_DB_USERNAME", "stockpilot.db.username", localProperties);
        String password = setting("STOCKPILOT_DB_PASSWORD", "stockpilot.db.password", localProperties);

        if (url == null || username == null || password == null) {
            throw new DatabaseConfigurationException(
                    "Database settings are missing. Set STOCKPILOT_DB_URL, "
                            + "STOCKPILOT_DB_USERNAME, and STOCKPILOT_DB_PASSWORD, "
                            + "or create config/application-local.properties.");
        }
        if (!url.startsWith("jdbc:mysql://")) {
            throw new DatabaseConfigurationException("STOCKPILOT_DB_URL must be a MySQL JDBC URL.");
        }
        return new DatabaseConfig(url, username, password);
    }

    private static String setting(String environmentName, String propertyName, Properties properties) {
        String environmentValue = System.getenv(environmentName);
        if (environmentValue != null && !environmentValue.isBlank()) {
            return environmentValue;
        }
        String propertyValue = properties.getProperty(propertyName);
        return propertyValue == null || propertyValue.isBlank() ? null : propertyValue;
    }
}
