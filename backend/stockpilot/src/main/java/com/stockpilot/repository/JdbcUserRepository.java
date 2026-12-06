package com.stockpilot.repository;

import com.stockpilot.database.ConnectionProvider;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

public class JdbcUserRepository implements UserRepository {
    private static final String FIND_BY_USERNAME_SQL = """
            SELECT u.id, u.username, u.password_hash, u.first_name, u.last_name, u.active, u.approved,
                   r.name AS role_name, p.code AS permission_code
            FROM users u
            LEFT JOIN user_roles ur ON ur.user_id = u.id
            LEFT JOIN roles r ON r.id = ur.role_id
            LEFT JOIN role_permissions rp ON rp.role_id = r.id
            LEFT JOIN permissions p ON p.id = rp.permission_id
            WHERE u.username = ?
            """;

    private final ConnectionProvider connectionProvider;

    public JdbcUserRepository(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    @Override
    public Optional<StoredUser> findByUsername(String username) throws SQLException {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_BY_USERNAME_SQL)) {
            statement.setString(1, username);
            try (ResultSet results = statement.executeQuery()) {
                if (!results.next()) {
                    return Optional.empty();
                }
                long id = results.getLong("id");
                String storedUsername = results.getString("username");
                String passwordHash = results.getString("password_hash");
                String firstName = results.getString("first_name");
                String lastName = results.getString("last_name");
                boolean active = results.getBoolean("active");
                boolean approved = results.getBoolean("approved");
                Set<String> roleNames = new TreeSet<>();
                Set<String> permissionCodes = new TreeSet<>();
                do {
                    String roleName = results.getString("role_name");
                    String permissionCode = results.getString("permission_code");
                    if (roleName != null) {
                        roleNames.add(roleName);
                    }
                    if (permissionCode != null) {
                        permissionCodes.add(permissionCode);
                    }
                } while (results.next());
                return Optional.of(new StoredUser(id, storedUsername, passwordHash, firstName,
                        lastName, active, approved, Set.copyOf(roleNames), Set.copyOf(permissionCodes)));
            }
        }
    }

    @Override
    public long countUsers() throws SQLException {
        try (Connection connection = connectionProvider.getConnection()) {
            return countUsers(connection);
        }
    }

    @Override
    public long countUsers(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet results = statement.executeQuery("SELECT COUNT(*) FROM users")) {
            results.next();
            return results.getLong(1);
        }
    }

    @Override
    public void lockAdministratorRole(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id FROM roles WHERE name = ? FOR UPDATE")) {
            statement.setString(1, "ADMIN");
            try (ResultSet results = statement.executeQuery()) {
                if (!results.next()) {
                    throw new SQLException("The administrator role has not been initialized.");
                }
            }
        }
    }

    @Override
    public long createAdministrator(Connection connection, AdministratorRegistration registration,
                                    String passwordHash) throws SQLException {
        String insertUserSql = """
                INSERT INTO users (username, password_hash, first_name, last_name, email, active)
                VALUES (?, ?, ?, ?, ?, TRUE)
                """;
        long userId;
        try (PreparedStatement statement = connection.prepareStatement(
                insertUserSql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, registration.username());
            statement.setString(2, passwordHash);
            statement.setString(3, registration.firstName());
            statement.setString(4, registration.lastName());
            if (registration.email() == null || registration.email().isBlank()) {
                statement.setNull(5, Types.VARCHAR);
            } else {
                statement.setString(5, registration.email());
            }
            statement.executeUpdate();
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (!generatedKeys.next()) {
                    throw new SQLException("The database did not return a new user identifier.");
                }
                userId = generatedKeys.getLong(1);
            }
        }

        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO user_roles (user_id, role_id)
                SELECT ?, id FROM roles WHERE name = ?
                """)) {
            statement.setLong(1, userId);
            statement.setString(2, "ADMIN");
            if (statement.executeUpdate() != 1) {
                throw new SQLException("The administrator role has not been initialized.");
            }
        }
        return userId;
    }

    @Override
    public void registerPending(Connection connection, AdministratorRegistration registration, String passwordHash)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO users (username,password_hash,first_name,last_name,email,active,approved)
                VALUES (?,?,?,?,?,FALSE,FALSE)
                """)) {
            statement.setString(1,registration.username());
            statement.setString(2,passwordHash);
            statement.setString(3,registration.firstName());
            statement.setString(4,registration.lastName());
            statement.setString(5,registration.email());
            statement.executeUpdate();
        }
    }

    @Override public boolean resetAdministratorPassword(Connection connection,String username,String passwordHash)throws SQLException{
        try(PreparedStatement statement=connection.prepareStatement("""
                UPDATE users u JOIN user_roles ur ON ur.user_id=u.id JOIN roles r ON r.id=ur.role_id
                SET u.password_hash=? WHERE u.username=? AND u.active=TRUE AND u.approved=TRUE AND r.name='ADMIN'
                """)){
            statement.setString(1,passwordHash);statement.setString(2,username);return statement.executeUpdate()==1;
        }
    }
}
