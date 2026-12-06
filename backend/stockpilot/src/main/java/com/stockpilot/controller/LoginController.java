package com.stockpilot.controller;

import com.stockpilot.database.DatabaseConfigurationException;
import com.stockpilot.model.AuthenticatedUser;
import com.stockpilot.security.SessionContext;
import com.stockpilot.service.AdministratorSetupException;
import com.stockpilot.service.AuthenticationException;
import com.stockpilot.service.AuthenticationService;
import com.stockpilot.service.DatabaseAccessException;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import java.util.Arrays;
import java.util.function.Consumer;

public class LoginController {
    @FXML
    private VBox loginPane;

    @FXML
    private VBox setupPane;

    @FXML
    private Label statusMessage;

    @FXML
    private TextField usernameField;

    @FXML
    private PasswordField passwordField;

    @FXML
    private TextField firstNameField;

    @FXML
    private TextField lastNameField;

    @FXML
    private TextField emailField;

    @FXML
    private TextField setupUsernameField;

    @FXML
    private PasswordField setupPasswordField;

    @FXML
    private PasswordField confirmPasswordField;

    @FXML
    private Button signInButton;

    @FXML
    private Button createAdministratorButton;

    @FXML
    private Button retryConnectionButton;

    private final AuthenticationService authenticationService;
    private final SessionContext sessionContext;
    private final Consumer<AuthenticatedUser> authenticatedAction;
    private boolean databaseReady;
    private boolean firstAdministratorRequired;

    public LoginController(AuthenticationService authenticationService, SessionContext sessionContext,
                           Consumer<AuthenticatedUser> authenticatedAction) {
        this.authenticationService = authenticationService;
        this.sessionContext = sessionContext;
        this.authenticatedAction = authenticatedAction;
    }

    @FXML
    private void initialize() {
        setFormMode(false);
        retryConnectionButton.setVisible(false);
        retryConnectionButton.setManaged(false);
        initializeDatabase();
    }

    @FXML
    private void retryConnection() {
        initializeDatabase();
    }

    @FXML
    private void signIn() {
        if (!databaseReady || firstAdministratorRequired) {
            return;
        }
        String username = usernameField.getText();
        char[] password = passwordField.getText().toCharArray();
        setBusy(true);

        Task<AuthenticatedUser> task = new Task<>() {
            @Override
            protected AuthenticatedUser call() {
                try {
                    return authenticationService.authenticate(username, password);
                } finally {
                    Arrays.fill(password, '\0');
                }
            }
        };
        task.setOnSucceeded(event -> completeSignIn(task.getValue()));
        task.setOnFailed(event -> showTaskFailure(task.getException()));
        start(task, "stockpilot-sign-in");
    }

    @FXML
    private void createAdministrator() {
        if (!databaseReady || !firstAdministratorRequired) {
            return;
        }
        if (!setupPasswordField.getText().equals(confirmPasswordField.getText())) {
            statusMessage.setText("The passwords do not match.");
            return;
        }

        String username = setupUsernameField.getText();
        String firstName = firstNameField.getText();
        String lastName = lastNameField.getText();
        String email = emailField.getText();
        char[] password = setupPasswordField.getText().toCharArray();
        setBusy(true);

        Task<AuthenticatedUser> task = new Task<>() {
            @Override
            protected AuthenticatedUser call() {
                try {
                    return authenticationService.createFirstAdministrator(
                            username, firstName, lastName, email, password);
                } finally {
                    Arrays.fill(password, '\0');
                }
            }
        };
        task.setOnSucceeded(event -> completeSignIn(task.getValue()));
        task.setOnFailed(event -> showTaskFailure(task.getException()));
        start(task, "stockpilot-admin-setup");
    }

    private void initializeDatabase() {
        databaseReady = false;
        setBusy(true);
        statusMessage.setText("Connecting to the database...");
        retryConnectionButton.setVisible(false);
        retryConnectionButton.setManaged(false);

        Task<Boolean> task = new Task<>() {
            @Override
            protected Boolean call() {
                return authenticationService.initialize();
            }
        };
        task.setOnSucceeded(event -> {
            databaseReady = true;
            firstAdministratorRequired = task.getValue();
            setFormMode(firstAdministratorRequired);
            setBusy(false);
            statusMessage.setText(firstAdministratorRequired
                    ? "Create the first administrator account to set up StockPilot."
                    : "Sign in to your StockPilot account.");
        });
        task.setOnFailed(event -> {
            setBusy(false);
            statusMessage.setText(userMessage(task.getException()));
            retryConnectionButton.setVisible(true);
            retryConnectionButton.setManaged(true);
        });
        start(task, "stockpilot-database-initialization");
    }

    private void setFormMode(boolean setupMode) {
        loginPane.setVisible(!setupMode);
        loginPane.setManaged(!setupMode);
        setupPane.setVisible(setupMode);
        setupPane.setManaged(setupMode);
    }

    private void completeSignIn(AuthenticatedUser user) {
        setBusy(false);
        sessionContext.signIn(user);
        authenticatedAction.accept(user);
    }

    private void showTaskFailure(Throwable failure) {
        setBusy(false);
        statusMessage.setText(userMessage(failure));
        passwordField.clear();
        setupPasswordField.clear();
        confirmPasswordField.clear();
    }

    private String userMessage(Throwable failure) {
        if (failure instanceof DatabaseConfigurationException
                || failure instanceof DatabaseAccessException
                || failure instanceof AuthenticationException
                || failure instanceof AdministratorSetupException) {
            return failure.getMessage();
        }
        return "The request could not be completed. Check the connection and try again.";
    }

    private void setBusy(boolean busy) {
        signInButton.setDisable(busy || !databaseReady || firstAdministratorRequired);
        createAdministratorButton.setDisable(busy || !databaseReady || !firstAdministratorRequired);
        retryConnectionButton.setDisable(busy);
        loginPane.setDisable(busy);
        setupPane.setDisable(busy);
    }

    private void start(Task<?> task, String threadName) {
        Thread thread = new Thread(task, threadName);
        thread.setDaemon(true);
        thread.start();
    }
}
