package com.stockpilot.controller;

import com.stockpilot.database.DatabaseConfigurationException;
import com.stockpilot.model.AuthenticatedUser;
import com.stockpilot.security.SessionContext;
import com.stockpilot.service.*;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

public class LoginController {
    @FXML private VBox loginPane,setupPane,registrationPane,recoveryPane,resetFieldsPane;
    @FXML private Label statusMessage;
    @FXML private TextField usernameField,visiblePasswordField,firstNameField,lastNameField,emailField,setupUsernameField,
            visibleSetupPasswordField,visibleConfirmPasswordField,registrationFirstName,registrationLastName,
            registrationEmail,registrationUsername,visibleRegistrationPassword,visibleRegistrationConfirmPassword,
            recoveryUsername,recoveryEmail,recoveryCode,visibleNewPassword,visibleConfirmNewPassword;
    @FXML private PasswordField passwordField,setupPasswordField,confirmPasswordField,registrationPassword,
            registrationConfirmPassword,newPassword,confirmNewPassword;
    @FXML private CheckBox showSignInPassword,showSetupPasswords,showRegistrationPasswords,showRecoveryPasswords;
    @FXML private Button signInButton,createAdministratorButton,registerButton,retryConnectionButton,
            sendRecoveryCodeButton,resetPasswordButton,registerLinkButton,forgotPasswordButton,
            registrationBackButton,recoveryBackButton;

    private final AuthenticationService authenticationService;
    private final PasswordRecoveryService recoveryService;
    private final SessionContext sessionContext;
    private final Consumer<AuthenticatedUser> authenticatedAction;
    private boolean databaseReady;
    private boolean firstAdministratorRequired;
    private Pane activePane=Pane.LOGIN;

    public LoginController(AuthenticationService authenticationService,PasswordRecoveryService recoveryService,
                           SessionContext sessionContext,Consumer<AuthenticatedUser> authenticatedAction){
        this.authenticationService=authenticationService;this.recoveryService=recoveryService;
        this.sessionContext=sessionContext;this.authenticatedAction=authenticatedAction;
    }
    @FXML private void initialize(){
        bindReveal(showSignInPassword,passwordField,visiblePasswordField);
        bindReveal(showSetupPasswords,setupPasswordField,visibleSetupPasswordField);
        bindReveal(showSetupPasswords,confirmPasswordField,visibleConfirmPasswordField);
        bindReveal(showRegistrationPasswords,registrationPassword,visibleRegistrationPassword);
        bindReveal(showRegistrationPasswords,registrationConfirmPassword,visibleRegistrationConfirmPassword);
        bindReveal(showRecoveryPasswords,newPassword,visibleNewPassword);
        bindReveal(showRecoveryPasswords,confirmNewPassword,visibleConfirmNewPassword);
        resetFieldsPane.setVisible(false);resetFieldsPane.setManaged(false);
        retryConnectionButton.setVisible(false);retryConnectionButton.setManaged(false);
        showPane(Pane.LOGIN);initializeDatabase();
    }
    private void bindReveal(CheckBox show,PasswordField secret,TextField visible){
        visible.textProperty().bindBidirectional(secret.textProperty());
        visible.visibleProperty().bind(show.selectedProperty());visible.managedProperty().bind(visible.visibleProperty());
        secret.visibleProperty().bind(show.selectedProperty().not());secret.managedProperty().bind(secret.visibleProperty());
    }
    @FXML private void retryConnection(){initializeDatabase();}
    @FXML private void showLogin(){
        if(firstAdministratorRequired){showPane(Pane.SETUP);return;}
        showPane(Pane.LOGIN);statusMessage.setText(databaseReady?"Sign in to your StockPilot account.":"");
    }
    @FXML private void showRegistration(){if(databaseReady&&!firstAdministratorRequired){showPane(Pane.REGISTRATION);statusMessage.setText("");}}
    @FXML private void showRecovery(){if(databaseReady&&!firstAdministratorRequired){
        showPane(Pane.RECOVERY);resetFieldsPane.setVisible(false);resetFieldsPane.setManaged(false);statusMessage.setText("");
    }}
    @FXML private void signIn(){
        if(!databaseReady||firstAdministratorRequired)return;
        String username=usernameField.getText();char[] password=passwordField.getText().toCharArray();setBusy(true);
        Task<AuthenticatedUser> task=new Task<>(){@Override protected AuthenticatedUser call(){try{return authenticationService.authenticate(username,password);}finally{Arrays.fill(password,'\0');}}};
        task.setOnSucceeded(e->{setBusy(false);sessionContext.signIn(task.getValue());authenticatedAction.accept(task.getValue());});
        task.setOnFailed(e->showTaskFailure(task.getException()));start(task,"stockpilot-sign-in");
    }
    @FXML private void createAdministrator(){
        if(!databaseReady||!firstAdministratorRequired)return;
        if(!setupPasswordField.getText().equals(confirmPasswordField.getText())){statusMessage.setText("The passwords do not match.");return;}
        String username=setupUsernameField.getText(),first=firstNameField.getText(),last=lastNameField.getText(),email=emailField.getText();
        char[] password=setupPasswordField.getText().toCharArray();setBusy(true);
        Task<AuthenticatedUser> task=new Task<>(){@Override protected AuthenticatedUser call(){try{return authenticationService.createFirstAdministrator(username,first,last,email,password);}finally{Arrays.fill(password,'\0');}}};
        task.setOnSucceeded(e->{setBusy(false);sessionContext.signIn(task.getValue());authenticatedAction.accept(task.getValue());});
        task.setOnFailed(e->showTaskFailure(task.getException()));start(task,"stockpilot-admin-setup");
    }
    @FXML private void registerAccount(){
        if(!databaseReady||firstAdministratorRequired)return;
        if(!registrationPassword.getText().equals(registrationConfirmPassword.getText())){statusMessage.setText("The passwords do not match.");return;}
        String username=registrationUsername.getText(),first=registrationFirstName.getText(),last=registrationLastName.getText(),email=registrationEmail.getText();
        char[] password=registrationPassword.getText().toCharArray();setBusy(true);
        Task<Void> task=new Task<>(){@Override protected Void call(){try{authenticationService.register(username,first,last,email,password);return null;}finally{Arrays.fill(password,'\0');}}};
        task.setOnSucceeded(e->{setBusy(false);showPane(Pane.LOGIN);usernameField.setText(username);registrationPassword.clear();registrationConfirmPassword.clear();statusMessage.setText("Your account is registered. An administrator must assign a role before you can sign in.");});
        task.setOnFailed(e->showTaskFailure(task.getException()));start(task,"stockpilot-registration");
    }
    @FXML private void sendRecoveryCode(){
        if(!databaseReady||firstAdministratorRequired)return;
        String username=recoveryUsername.getText(),email=recoveryEmail.getText();setBusy(true);
        Task<String> task=new Task<>(){@Override protected String call(){return recoveryService.requestCode(username,email);}};
        task.setOnSucceeded(e->{setBusy(false);resetFieldsPane.setVisible(true);resetFieldsPane.setManaged(true);statusMessage.setText(task.getValue());});
        task.setOnFailed(e->showTaskFailure(task.getException()));start(task,"stockpilot-password-recovery-request");
    }
    @FXML private void resetPassword(){
        if(!databaseReady||firstAdministratorRequired)return;
        if(!newPassword.getText().equals(confirmNewPassword.getText())){statusMessage.setText("The passwords do not match.");return;}
        String username=recoveryUsername.getText(),email=recoveryEmail.getText(),token=recoveryCode.getText();
        char[] password=newPassword.getText().toCharArray(),confirmation=confirmNewPassword.getText().toCharArray();setBusy(true);
        Task<Void> task=new Task<>(){@Override protected Void call(){try{recoveryService.resetPassword(username,email,token,password,confirmation);return null;}finally{Arrays.fill(password,'\0');Arrays.fill(confirmation,'\0');}}};
        task.setOnSucceeded(e->{setBusy(false);showPane(Pane.LOGIN);usernameField.setText(username);passwordField.clear();newPassword.clear();confirmNewPassword.clear();recoveryCode.clear();statusMessage.setText("Your password has been reset. Sign in with your new password.");});
        task.setOnFailed(e->showTaskFailure(task.getException()));start(task,"stockpilot-password-reset");
    }
    private void initializeDatabase(){
        databaseReady=false;setBusy(true);statusMessage.setText("Connecting to the database...");retryConnectionButton.setVisible(false);retryConnectionButton.setManaged(false);
        Task<Boolean> task=new Task<>(){@Override protected Boolean call(){return authenticationService.initialize();}};
        task.setOnSucceeded(e->{databaseReady=true;firstAdministratorRequired=task.getValue();showPane(firstAdministratorRequired?Pane.SETUP:Pane.LOGIN);setBusy(false);statusMessage.setText(firstAdministratorRequired?"Create the first administrator account to set up StockPilot.":"Sign in to your StockPilot account.");});
        task.setOnFailed(e->{setBusy(false);showPane(Pane.LOGIN);statusMessage.setText(userMessage(task.getException()));retryConnectionButton.setVisible(true);retryConnectionButton.setManaged(true);});
        start(task,"stockpilot-database-initialization");
    }
    private void showPane(Pane pane){activePane=pane;loginPane.setVisible(pane==Pane.LOGIN);loginPane.setManaged(pane==Pane.LOGIN);setupPane.setVisible(pane==Pane.SETUP);setupPane.setManaged(pane==Pane.SETUP);registrationPane.setVisible(pane==Pane.REGISTRATION);registrationPane.setManaged(pane==Pane.REGISTRATION);recoveryPane.setVisible(pane==Pane.RECOVERY);recoveryPane.setManaged(pane==Pane.RECOVERY);}
    private void showTaskFailure(Throwable failure){setBusy(false);statusMessage.setText(userMessage(failure));passwordField.clear();setupPasswordField.clear();confirmPasswordField.clear();registrationPassword.clear();registrationConfirmPassword.clear();newPassword.clear();confirmNewPassword.clear();}
    private String userMessage(Throwable failure){
        if(failure instanceof DatabaseConfigurationException||failure instanceof DatabaseAccessException
                ||failure instanceof AuthenticationException||failure instanceof AccountPendingException
                ||failure instanceof AdministratorSetupException||failure instanceof PasswordRecoveryException
                ||failure instanceof EmailDeliveryException)return failure.getMessage();
        return "The request could not be completed. Check the connection and try again.";
    }
    private void setBusy(boolean busy){
        loginPane.setDisable(busy);setupPane.setDisable(busy);registrationPane.setDisable(busy);recoveryPane.setDisable(busy);
        signInButton.setDisable(busy||!databaseReady||firstAdministratorRequired);createAdministratorButton.setDisable(busy||!databaseReady||!firstAdministratorRequired);
        registerButton.setDisable(busy||!databaseReady||firstAdministratorRequired);sendRecoveryCodeButton.setDisable(busy||!databaseReady||firstAdministratorRequired);resetPasswordButton.setDisable(busy||!databaseReady||firstAdministratorRequired);retryConnectionButton.setDisable(busy);
    }
    private void start(Task<?> task,String threadName){Thread thread=new Thread(task,threadName);thread.setDaemon(true);thread.start();}
    private enum Pane{LOGIN,SETUP,REGISTRATION,RECOVERY}
}
