package com.stockpilot.app;

import com.stockpilot.controller.LoginController;
import com.stockpilot.controller.MainShellController;
import com.stockpilot.database.ConnectionProvider;
import com.stockpilot.database.DatabaseConfig;
import com.stockpilot.database.DatabaseInitializer;
import com.stockpilot.database.TransactionManager;
import com.stockpilot.database.SmtpConfig;
import com.stockpilot.repository.JdbcUserRepository;
import com.stockpilot.repository.JdbcReferenceDataRepository;
import com.stockpilot.repository.JdbcPasswordRecoveryRepository;
import com.stockpilot.repository.JdbcUserManagementRepository;
import com.stockpilot.security.PasswordHasher;
import com.stockpilot.security.SessionContext;
import com.stockpilot.service.AuthenticationService;
import com.stockpilot.service.ReferenceDataService;
import com.stockpilot.service.PasswordRecoveryService;
import com.stockpilot.service.SmtpEmailSender;
import com.stockpilot.service.UserManagementService;
import com.stockpilot.controller.ReferenceDataWorkspace;
import com.stockpilot.controller.UserManagementWorkspace;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.sql.DriverManager;

public class StockPilotApplication extends Application {
    private static final double WINDOW_WIDTH = 1366;
    private static final double WINDOW_HEIGHT = 840;
    private static final double MINIMUM_WINDOW_WIDTH = 1180;
    private static final double MINIMUM_WINDOW_HEIGHT = 720;
    private static final double LOGIN_WINDOW_WIDTH = 900;
    private static final double LOGIN_WINDOW_HEIGHT = 680;

    private Stage primaryStage;
    private AuthenticationService authenticationService;
    private SessionContext sessionContext;
    private ReferenceDataService referenceDataService;
    private UserManagementService userManagementService;
    private PasswordRecoveryService passwordRecoveryService;

    @Override
    public void start(Stage stage) throws IOException {
        primaryStage = stage;
        ConnectionProvider connectionProvider = () -> {
            DatabaseConfig config = DatabaseConfig.load();
            return DriverManager.getConnection(config.url(), config.username(), config.password());
        };
        TransactionManager transactionManager = new TransactionManager(connectionProvider);
        sessionContext = new SessionContext();
        referenceDataService = new ReferenceDataService(new JdbcReferenceDataRepository(connectionProvider), connectionProvider, transactionManager, sessionContext);
        userManagementService = new UserManagementService(new JdbcUserManagementRepository(connectionProvider),transactionManager,sessionContext);
        PasswordHasher passwordHasher=new PasswordHasher();
        passwordRecoveryService = new PasswordRecoveryService(new JdbcPasswordRecoveryRepository(),connectionProvider,
                transactionManager,passwordHasher,()->new SmtpEmailSender(SmtpConfig.load()));
        JdbcUserRepository userRepository = new JdbcUserRepository(connectionProvider);
        authenticationService = new AuthenticationService(
                new DatabaseInitializer(connectionProvider, transactionManager),
                userRepository,
                transactionManager,
                passwordHasher);

        primaryStage.setTitle("StockPilot");
        showLogin();
        stage.show();
    }

    private void showLogin() {
        FXMLLoader loader = new FXMLLoader(StockPilotApplication.class.getResource("/fxml/LoginView.fxml"));
        loader.setControllerFactory(type -> {
            if (type == LoginController.class) {
                return new LoginController(authenticationService,passwordRecoveryService,sessionContext,user->showMainShell());
            }
            throw new IllegalArgumentException("Unsupported controller: " + type.getName());
        });
        setScene(loader, LOGIN_WINDOW_WIDTH, LOGIN_WINDOW_HEIGHT, 520, 520);
    }

    private void showMainShell() {
        FXMLLoader loader = new FXMLLoader(StockPilotApplication.class.getResource("/fxml/MainShell.fxml"));
        loader.setControllerFactory(type -> {
            if (type == MainShellController.class) {
                return new MainShellController(sessionContext, this::showLogin, this::loadWorkspace);
            }
            throw new IllegalArgumentException("Unsupported controller: " + type.getName());
        });
        setScene(loader, WINDOW_WIDTH, WINDOW_HEIGHT, MINIMUM_WINDOW_WIDTH, MINIMUM_WINDOW_HEIGHT);
    }

    private javafx.scene.Node loadWorkspace(String name) {
        ReferenceDataWorkspace.Area area = switch (name) {
            case "Products" -> ReferenceDataWorkspace.Area.PRODUCTS;
            case "Categories" -> ReferenceDataWorkspace.Area.CATEGORIES;
            case "Suppliers" -> ReferenceDataWorkspace.Area.SUPPLIERS;
            case "Warehouses" -> ReferenceDataWorkspace.Area.WAREHOUSES;
            default -> null;
        };
        if(area!=null)return new ReferenceDataWorkspace(area,referenceDataService,sessionContext).node();
        if("Users & roles".equals(name))return new UserManagementWorkspace(userManagementService,sessionContext).node();
        return null;
    }

    private void setScene(FXMLLoader loader, double width, double height, double minimumWidth,
                          double minimumHeight) {
        try {
            Scene scene = new Scene(loader.load(), width, height);
            scene.getStylesheets().add(StockPilotApplication.class
                    .getResource("/css/styles.css").toExternalForm());
            primaryStage.setMinWidth(minimumWidth);
            primaryStage.setMinHeight(minimumHeight);
            primaryStage.setScene(scene);
        } catch (IOException exception) {
            throw new IllegalStateException("A required application screen could not be loaded.", exception);
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
