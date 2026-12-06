package com.stockpilot.controller;

import com.stockpilot.model.AuthenticatedUser;
import com.stockpilot.security.SessionContext;
import com.stockpilot.service.AuthenticationService;
import com.stockpilot.service.PasswordRecoveryService;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.CheckBox;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.net.URL;
import java.lang.reflect.Field;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class LoginViewFxmlTest {
    private static Parent root;
    private static LoginController controller;

    @BeforeAll
    static void loadLoginView() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        Platform.startup(started::countDown);
        assertTrue(started.await(10, TimeUnit.SECONDS), "JavaFX toolkit did not start.");
        root = onFxThread(() -> {
            URL resource = LoginViewFxmlTest.class.getResource("/fxml/LoginView.fxml");
            assertNotNull(resource, "LoginView.fxml must be packaged.");
            FXMLLoader loader = new FXMLLoader(resource);
            loader.setControllerFactory(type -> {
                AuthenticationService authentication = new AuthenticationService(null, null, null, null) {
                    @Override public boolean initialize() { return false; }
                };
                PasswordRecoveryService recovery = new PasswordRecoveryService(null, null, null, null, null);
                controller = new LoginController(authentication, recovery, new SessionContext(), user -> {});
                return controller;
            });
            return loader.load();
        });
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (isDisabled("signInButton") && System.nanoTime() < deadline) Thread.sleep(20);
        assertFalse(isDisabled("signInButton"), "Login controls should enable after initialization.");
    }

    @AfterAll
    static void stopJavaFx() throws Exception {
        if (Platform.isFxApplicationThread()) Platform.exit();
        else onFxThread(() -> { Platform.exit(); return null; });
    }

    @Test
    void loginOffersRegistrationAndRecoveryAndBothReturnToLogin() throws Exception {
        onFxThread(() -> {
            ((javafx.scene.control.Button) node("registerLinkButton")).fire();
            assertTrue(node("registrationPane").isVisible());
            ((javafx.scene.control.Button) node("registrationBackButton")).fire();
            assertTrue(node("loginPane").isVisible());
            ((javafx.scene.control.Button) node("forgotPasswordButton")).fire();
            assertTrue(node("recoveryPane").isVisible());
            ((javafx.scene.control.Button) node("recoveryBackButton")).fire();
            assertTrue(node("loginPane").isVisible());
            return null;
        });
    }

    @Test
    void showPasswordCheckboxRevealsTheSamePasswordValue() throws Exception {
        onFxThread(() -> {
            PasswordField secret = (PasswordField) node("passwordField");
            TextField visible = (TextField) node("visiblePasswordField");
            CheckBox show = (CheckBox) node("showSignInPassword");
            secret.setText("sample-password");
            assertEquals(secret.getText(), visible.getText());
            assertFalse(visible.isVisible());
            show.setSelected(true);
            assertTrue(visible.isVisible());
            assertFalse(secret.isVisible());
            show.setSelected(false);
            assertTrue(secret.isVisible());
            return null;
        });
    }

    @Test
    void loginFieldsAndActionsHaveAccessibleEnglishNames() throws Exception {
        onFxThread(() -> {
            assertEquals("Username", node("usernameField").getAccessibleText());
            assertEquals("Password", node("passwordField").getAccessibleText());
            assertEquals("Show password", node("showSignInPassword").getAccessibleText());
            assertEquals("Sign in", ((javafx.scene.control.Button) node("signInButton")).getText());
            return null;
        });
    }

    private static boolean isDisabled(String id) throws Exception {
        return onFxThread(() -> node(id).isDisable());
    }

    private static javafx.scene.Node node(String fieldName) {
        try {
            Field field = LoginController.class.getDeclaredField(fieldName);
            field.setAccessible(true);
            Object value = field.get(controller);
            assertInstanceOf(javafx.scene.Node.class, value, "Missing JavaFX node: " + fieldName);
            return (javafx.scene.Node) value;
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Cannot inspect JavaFX field: " + fieldName, exception);
        }
    }

    private static <T> T onFxThread(Callable<T> action) throws Exception {
        if (Platform.isFxApplicationThread()) return action.call();
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(10, TimeUnit.SECONDS);
    }
}
