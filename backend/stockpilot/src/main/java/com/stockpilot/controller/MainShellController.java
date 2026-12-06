package com.stockpilot.controller;

import com.stockpilot.model.AuthenticatedUser;
import com.stockpilot.security.SessionContext;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.scene.Node;
import java.util.function.Function;

import java.util.List;

public class MainShellController {
    @FXML
    private VBox navigationContainer;

    @FXML
    private Label screenTitle;

    @FXML
    private VBox contentPane;

    @FXML
    private Label userName;

    @FXML
    private Label userRole;

    private Button activeNavigationButton;
    private Button dashboardButton;
    private final SessionContext sessionContext;
    private final Runnable signOutAction;
    private final Function<String, Node> workspaceLoader;

    public MainShellController(SessionContext sessionContext, Runnable signOutAction, Function<String, Node> workspaceLoader) {
        this.sessionContext = sessionContext;
        this.signOutAction = signOutAction;
        this.workspaceLoader = workspaceLoader;
    }

    @FXML
    private void initialize() {
        AuthenticatedUser user = sessionContext.currentUser().orElseThrow(
                () -> new IllegalStateException("A signed-in user is required to open the application shell."));
        userName.setText(user.displayName());
        userRole.setText(String.join(", ", user.roleNames()));

        addNavigationGroup("OVERVIEW", List.of(new NavigationItem("Dashboard", "DASHBOARD_VIEW")));
        addNavigationGroup("CATALOG & PARTNERS", List.of(
                new NavigationItem("Products", "PRODUCT_VIEW"),
                new NavigationItem("Categories", "CATEGORY_VIEW"),
                new NavigationItem("Suppliers", "SUPPLIER_VIEW"),
                new NavigationItem("Customers", "CUSTOMER_VIEW"),
                new NavigationItem("Warehouses", "WAREHOUSE_VIEW")));
        addNavigationGroup("INVENTORY & OPERATIONS", List.of(
                new NavigationItem("Inventory", "INVENTORY_VIEW"),
                new NavigationItem("Stock movements", "MOVEMENT_VIEW"),
                new NavigationItem("Transfers", "TRANSFER_VIEW"),
                new NavigationItem("Stocktakes", "STOCKTAKE_VIEW")));
        addNavigationGroup("PURCHASING & SALES", List.of(
                new NavigationItem("Purchase orders", "PURCHASE_ORDER_VIEW"),
                new NavigationItem("Goods receipts", "GOODS_RECEIPT_VIEW"),
                new NavigationItem("Sales & checkout", "SALE_VIEW"),
                new NavigationItem("Invoices", "INVOICE_VIEW"),
                new NavigationItem("Returns", "RETURN_VIEW")));
        addNavigationGroup("ANALYTICS & ADMINISTRATION", List.of(
                new NavigationItem("Reports", "REPORT_VIEW"),
                new NavigationItem("Activity log", "ACTIVITY_LOG_VIEW"),
                new NavigationItem("Users & roles", "USER_VIEW")));

        if (dashboardButton != null) {
            selectWorkspace(dashboardButton, "Dashboard");
        }
    }

    @FXML
    private void signOut() {
        sessionContext.signOut();
        signOutAction.run();
    }

    private void addNavigationGroup(String title, List<NavigationItem> items) {
        List<Button> groupButtons = items.stream()
                .filter(item -> sessionContext.hasPermission(item.permissionCode()))
                .map(item -> navigationButton(item))
                .toList();
        if (groupButtons.isEmpty()) {
            return;
        }

        Label groupTitle = new Label(title);
        groupTitle.getStyleClass().add("navigation-group-title");
        VBox.setMargin(groupTitle, new Insets(18, 12, 6, 12));
        navigationContainer.getChildren().add(groupTitle);
        navigationContainer.getChildren().addAll(groupButtons);
    }

    private Button navigationButton(NavigationItem item) {
        Button button = new Button(item.label());
        button.getStyleClass().add("navigation-button");
        button.setMaxWidth(Double.MAX_VALUE);
        button.setOnAction(event -> selectWorkspace(button, item.label()));
        if ("Dashboard".equals(item.label())) {
            dashboardButton = button;
        }
        return button;
    }

    private void selectWorkspace(Button selectedButton, String workspaceName) {
        if (activeNavigationButton != null) {
            activeNavigationButton.getStyleClass().remove("navigation-button-active");
        }
        activeNavigationButton = selectedButton;
        activeNavigationButton.getStyleClass().add("navigation-button-active");
        showWorkspace(workspaceName);
    }

    private void showWorkspace(String workspaceName) {
        screenTitle.setText(workspaceName);
        contentPane.getChildren().clear();
        Node workspace = workspaceLoader.apply(workspaceName);
        if (workspace != null) {
            contentPane.getChildren().add(workspace);
            VBox.setVgrow(workspace, javafx.scene.layout.Priority.ALWAYS);
            return;
        }

        Label heading = new Label(workspaceName);
        heading.getStyleClass().add("workspace-heading");
        Label message = new Label("This workspace will be available in a later implementation milestone.");
        message.getStyleClass().add("text-secondary");

        VBox emptyState = new VBox(8, heading, message);
        emptyState.getStyleClass().add("workspace-empty-state");
        contentPane.getChildren().add(emptyState);
    }

    private record NavigationItem(String label, String permissionCode) {
    }
}
