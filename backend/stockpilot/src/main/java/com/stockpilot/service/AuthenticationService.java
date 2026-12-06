package com.stockpilot.service;

import com.stockpilot.database.DatabaseConfigurationException;
import com.stockpilot.database.DatabaseInitializer;
import com.stockpilot.database.TransactionManager;
import com.stockpilot.model.AuthenticatedUser;
import com.stockpilot.repository.StoredUser;
import com.stockpilot.repository.UserRepository;
import com.stockpilot.security.PasswordHasher;

import java.sql.SQLException;
import java.util.Locale;

public class AuthenticationService {
    private static final int MINIMUM_PASSWORD_LENGTH = 12;
    private static final int MAXIMUM_PASSWORD_LENGTH = 128;

    private final DatabaseInitializer databaseInitializer;
    private final UserRepository userRepository;
    private final TransactionManager transactionManager;
    private final PasswordHasher passwordHasher;

    public AuthenticationService(DatabaseInitializer databaseInitializer,
                                  UserRepository userRepository,
                                  TransactionManager transactionManager,
                                  PasswordHasher passwordHasher) {
        this.databaseInitializer = databaseInitializer;
        this.userRepository = userRepository;
        this.transactionManager = transactionManager;
        this.passwordHasher = passwordHasher;
    }

    public boolean initialize() {
        try {
            databaseInitializer.initialize();
            return userRepository.countUsers() == 0;
        } catch (DatabaseConfigurationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DatabaseAccessException(
                    "The database is unavailable. Check the local connection settings and make sure MySQL is running.",
                    exception);
        }
    }

    public AuthenticatedUser authenticate(String username, char[] password) {
        if (username == null || username.isBlank() || password == null
                || password.length == 0 || password.length > MAXIMUM_PASSWORD_LENGTH) {
            throw invalidCredentials();
        }

        try {
            StoredUser user = userRepository.findByUsername(username.trim()).orElseThrow(
                    AuthenticationService::invalidCredentials);
            if (!passwordHasher.verify(password, user.passwordHash())) {
                throw invalidCredentials();
            }
            if (!user.approved()) {
                throw new AccountPendingException("Your account is waiting for an administrator to assign your role.");
            }
            if (!user.active()) {
                throw invalidCredentials();
            }
            return toAuthenticatedUser(user);
        } catch (AuthenticationException exception) {
            throw exception;
        } catch (SQLException exception) {
            throw new DatabaseAccessException(
                    "The sign-in request could not be completed. Check the database connection and try again.",
                    exception);
        }
    }

    public void register(String username, String firstName, String lastName, String email, char[] password) {
        String normalizedUsername=username==null?"":username.trim();
        String normalizedFirstName=firstName==null?"":firstName.trim();
        String normalizedLastName=lastName==null?"":lastName.trim();
        String normalizedEmail=email==null?"":email.trim().toLowerCase(Locale.ROOT);
        validateRegistration(normalizedUsername,normalizedFirstName,normalizedLastName,normalizedEmail,password);
        String hash=passwordHasher.hash(password);
        try {
            transactionManager.execute(connection -> {
                userRepository.registerPending(connection,new UserRepository.AdministratorRegistration(
                        normalizedUsername,normalizedFirstName,normalizedLastName,normalizedEmail),hash);
                return null;
            });
        } catch (SQLException exception) {
            if(isDuplicateKey(exception)) throw new AdministratorSetupException("That username is already in use.");
            throw new DatabaseAccessException("The account could not be registered. Check the database connection and try again.",exception);
        }
    }

    public void resetAdministratorPasswordLocally(String username,char[] password,char[] confirmation){
        String normalized=username==null?"":username.trim();
        if(normalized.isBlank()||normalized.length()>50)throw new AdministratorSetupException("Enter the administrator username.");
        validatePassword(password);
        if(confirmation==null||!constantTimeEquals(password,confirmation))
            throw new AdministratorSetupException("The passwords do not match.");
        String hash=passwordHasher.hash(password);
        try{
            boolean changed=transactionManager.execute(connection->userRepository.resetAdministratorPassword(connection,normalized,hash));
            if(!changed)throw new AdministratorSetupException("No active administrator account matched that username.");
        }catch(SQLException exception){throw new DatabaseAccessException("The administrator password could not be reset.",exception);}
    }

    private void validatePassword(char[] password){
        if(password==null||password.length<MINIMUM_PASSWORD_LENGTH||password.length>MAXIMUM_PASSWORD_LENGTH)
            throw new AdministratorSetupException("Use a password between 12 and 128 characters.");
    }
    private static boolean constantTimeEquals(char[] left,char[] right){
        int difference=left.length^right.length;int maximum=Math.max(left.length,right.length);
        for(int i=0;i<maximum;i++)difference|=(i<left.length?left[i]:0)^(i<right.length?right[i]:0);
        return difference==0;
    }

    private void validateRegistration(String username,String firstName,String lastName,String email,char[] password) {
        if(username.isBlank()||username.length()>50||firstName.isBlank()||firstName.length()>100
                ||lastName.isBlank()||lastName.length()>100||email.length()>254
                ||!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new AdministratorSetupException("Enter a valid username, name, and email address.");
        }
        if(password==null||password.length<MINIMUM_PASSWORD_LENGTH||password.length>MAXIMUM_PASSWORD_LENGTH) {
            throw new AdministratorSetupException("Use a password between 12 and 128 characters.");
        }
    }

    public AuthenticatedUser createFirstAdministrator(String username, String firstName,
                                                       String lastName, String email, char[] password) {
        String normalizedUsername = username == null ? "" : username.trim();
        String normalizedFirstName = firstName == null ? "" : firstName.trim();
        String normalizedLastName = lastName == null ? "" : lastName.trim();
        String normalizedEmail = email == null || email.isBlank() ? null : email.trim();
        validateAdministrator(normalizedUsername, normalizedFirstName, normalizedLastName, normalizedEmail, password);

        String passwordHash = passwordHasher.hash(password);
        try {
            transactionManager.execute(connection -> {
                userRepository.lockAdministratorRole(connection);
                if (userRepository.countUsers(connection) != 0) {
                    throw new AdministratorSetupException(
                            "An administrator account already exists. Sign in with an existing account.");
                }
                userRepository.createAdministrator(connection,
                        new UserRepository.AdministratorRegistration(normalizedUsername,
                                normalizedFirstName, normalizedLastName, normalizedEmail), passwordHash);
                return null;
            });
            StoredUser user = userRepository.findByUsername(normalizedUsername)
                    .orElseThrow(() -> new SQLException("The new administrator account could not be loaded."));
            return toAuthenticatedUser(user);
        } catch (AdministratorSetupException exception) {
            throw exception;
        } catch (SQLException exception) {
            if (isDuplicateKey(exception)) {
                throw new AdministratorSetupException("That username is already in use.");
            }
            throw new DatabaseAccessException(
                    "The administrator account could not be created. Check the database connection and try again.",
                    exception);
        }
    }

    private void validateAdministrator(String username, String firstName, String lastName,
                                       String email, char[] password) {
        if (username.isBlank() || username.length() > 50
                || firstName.isBlank() || firstName.length() > 100
                || lastName.isBlank() || lastName.length() > 100
                || (email != null && (email.length() > 254 || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")))) {
            throw new AdministratorSetupException("Enter a valid username, name, and email address.");
        }
        validatePassword(password);
    }

    private AuthenticatedUser toAuthenticatedUser(StoredUser user) {
        return new AuthenticatedUser(user.id(), user.username(), user.firstName(), user.lastName(),
                user.roleNames(), user.permissionCodes());
    }

    private static AuthenticationException invalidCredentials() {
        return new AuthenticationException("Username or password is incorrect.");
    }

    private static boolean isDuplicateKey(SQLException exception) {
        return "23000".equals(exception.getSQLState()) && exception.getErrorCode() == 1062;
    }
}
