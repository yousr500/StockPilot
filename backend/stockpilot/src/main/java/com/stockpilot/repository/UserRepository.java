package com.stockpilot.repository;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

public interface UserRepository {
    Optional<StoredUser> findByUsername(String username) throws SQLException;

    long countUsers() throws SQLException;

    long countUsers(Connection connection) throws SQLException;

    void lockAdministratorRole(Connection connection) throws SQLException;

    long createAdministrator(Connection connection, AdministratorRegistration registration,
                             String passwordHash) throws SQLException;

    void registerPending(Connection connection, AdministratorRegistration registration,
                         String passwordHash) throws SQLException;

    boolean resetAdministratorPassword(Connection connection,String username,String passwordHash)throws SQLException;

    record AdministratorRegistration(String username, String firstName, String lastName, String email) {
    }
}
