package com.stockpilot.controller;

import com.stockpilot.model.ManagedUser;
import com.stockpilot.model.RoleProfile;
import com.stockpilot.security.SessionContext;
import com.stockpilot.service.UserManagementService;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

public final class UserManagementWorkspace {
    private final UserManagementService service;
    private final SessionContext session;
    private final VBox root=new VBox(16);
    private final TableView<ManagedUser> table=new TableView<>();
    private final TextField search=new TextField();
    private final Label status=new Label();
    private List<ManagedUser> allUsers=List.of();

    public UserManagementWorkspace(UserManagementService service,SessionContext session){this.service=service;this.session=session;build();refresh();}
    public Node node(){return root;}
    private void build(){
        root.setPadding(new Insets(4));
        Label title=new Label("Users & roles");title.getStyleClass().add("workspace-heading");
        Label subtitle=new Label("Review registrations and assign an actor role before an account can sign in.");subtitle.getStyleClass().add("text-secondary");
        search.setPromptText("Search username, name, or email");search.setAccessibleText("Search users");search.setOnAction(e->filter());
        Button searchButton=new Button("Search");searchButton.setOnAction(e->filter());
        Button refresh=new Button("Refresh");refresh.setOnAction(e->refresh());
        HBox toolbar=new HBox(10,search,searchButton,refresh);toolbar.setAlignment(Pos.CENTER_LEFT);HBox.setHgrow(search,Priority.ALWAYS);
        configureColumns();table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("No user accounts found."));VBox.setVgrow(table,Priority.ALWAYS);
        status.getStyleClass().add("text-secondary");root.getChildren().addAll(new VBox(4,title,subtitle),toolbar,table,status);
    }
    private void configureColumns(){
        column("Username",ManagedUser::username);column("Name",ManagedUser::fullName);column("Email",u->u.email()==null?"—":u.email());
        column("Roles",u->u.roleNames().isEmpty()?"None assigned":String.join(", ",u.roleNames()));column("Status",ManagedUser::status);
        TableColumn<ManagedUser,ManagedUser> action=new TableColumn<>("Actions");
        action.setCellValueFactory(c->new javafx.beans.property.ReadOnlyObjectWrapper<>(c.getValue()));
        action.setCellFactory(col->new TableCell<>(){
            private final Button assign=new Button("Assign roles / approve"),toggle=new Button();
            private final HBox actions=new HBox(6,assign,toggle);
            {assign.setOnAction(e->{ManagedUser u=getTableRow().getItem();if(u!=null)loadRolesAndEdit(u);});toggle.setOnAction(e->{ManagedUser u=getTableRow().getItem();if(u!=null)toggle(u);});}
            @Override protected void updateItem(ManagedUser user,boolean empty){super.updateItem(user,empty);if(empty||user==null){setGraphic(null);return;}
                assign.setVisible(session.hasPermission("ROLE_MANAGE"));assign.setManaged(assign.isVisible());
                boolean approved=user.approved();toggle.setVisible(approved&&session.hasPermission("USER_MANAGE"));toggle.setManaged(toggle.isVisible());
                toggle.setText(user.active()?"Deactivate":"Reactivate");toggle.setDisable(!user.active()&&user.roleNames().isEmpty());
                setGraphic(actions);
            }
        });table.getColumns().add(action);
    }
    private void column(String title,java.util.function.Function<ManagedUser,String> value){TableColumn<ManagedUser,String> column=new TableColumn<>(title);column.setCellValueFactory(c->new SimpleStringProperty(value.apply(c.getValue())));table.getColumns().add(column);}
    private void refresh(){run("Loading accounts...",service::users,users->{allUsers=users;filter();});}
    private void filter(){String q=search.getText()==null?"":search.getText().trim().toLowerCase();table.getItems().setAll(allUsers.stream().filter(u->q.isEmpty()||u.username().toLowerCase().contains(q)||u.fullName().toLowerCase().contains(q)||(u.email()!=null&&u.email().toLowerCase().contains(q))).toList());status.setText(table.getItems().size()+" account(s); "+allUsers.stream().filter(u->!u.approved()).count()+" waiting for role assignment.");}
    private void loadRolesAndEdit(ManagedUser user){run("Loading role permissions...",service::roles,roles->showRoleDialog(user,roles));}
    private void showRoleDialog(ManagedUser user,List<RoleProfile> roles){
        Dialog<Set<Long>> dialog=new Dialog<>();dialog.setTitle("Assign roles to "+user.username());
        ButtonType saveType=new ButtonType(user.approved()?"Save roles":"Assign roles and approve",ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL,saveType);
        VBox content=new VBox(10);content.setPadding(new Insets(16));
        Label explanation=new Label(user.approved()?"Select the actor roles for this account.":"This account cannot sign in until at least one role is assigned.");explanation.setWrapText(true);
        Label permissions=new Label("Select a role to review its permissions.");permissions.setWrapText(true);permissions.getStyleClass().add("text-secondary");
        VBox choices=new VBox(8);Set<Long> selected=new HashSet<>();
        Runnable updatePermissionSummary=()->{
            List<String> selectedRoleNames=roles.stream().filter(role->selected.contains(role.id())).map(RoleProfile::name).toList();
            List<String> permissionCodes=roles.stream().filter(role->selected.contains(role.id()))
                    .flatMap(role->role.permissionCodes().stream()).distinct().sorted().toList();
            permissions.setText(selectedRoleNames.isEmpty()?"Select a role to review its permissions."
                    :"Permissions for "+String.join(", ",selectedRoleNames)+": "+String.join(", ",permissionCodes));
        };
        for(RoleProfile role:roles){CheckBox check=new CheckBox(role.name()+(role.description()==null?"":" — "+role.description()));check.setUserData(role);check.setSelected(user.roleNames().contains(role.name()));if(check.isSelected())selected.add(role.id());
            check.setOnAction(e->{if(check.isSelected())selected.add(role.id());else selected.remove(role.id());updatePermissionSummary.run();});choices.getChildren().add(check);}
        updatePermissionSummary.run();
        content.getChildren().addAll(explanation,choices,new Separator(),permissions);dialog.getDialogPane().setContent(content);
        Node save=dialog.getDialogPane().lookupButton(saveType);save.addEventFilter(javafx.event.ActionEvent.ACTION,e->{if(selected.isEmpty()){e.consume();showError("Assign at least one role before approving this account.");}});
        dialog.setResultConverter(button->button==saveType?Set.copyOf(selected):null);
        dialog.showAndWait().ifPresent(roleIds->run("Saving role assignment...",()->{service.assignRoles(user.id(),roleIds);return null;},v->refresh()));
    }
    private void toggle(ManagedUser user){boolean active=user.active();Alert alert=new Alert(Alert.AlertType.CONFIRMATION,(active?"Deactivate ":"Reactivate ")+user.username()+"?",ButtonType.CANCEL,ButtonType.OK);alert.setHeaderText(null);alert.showAndWait().filter(b->b==ButtonType.OK).ifPresent(b->run("Updating account...",()->{service.setActive(user.id(),!active);return null;},v->refresh()));}
    private <T>void run(String message,TaskWork<T> work,Consumer<T> success){status.setText(message);Task<T> task=new Task<>(){@Override protected T call(){return work.run();}};task.setOnSucceeded(e->success.accept(task.getValue()));task.setOnFailed(e->{status.setText("Action failed.");showError(task.getException().getMessage());});Thread thread=new Thread(task,"stockpilot-users");thread.setDaemon(true);thread.start();}
    @FunctionalInterface private interface TaskWork<T>{T run();}
    private void showError(String message){Platform.runLater(()->{Alert alert=new Alert(Alert.AlertType.ERROR,message==null?"The account action could not be completed.":message,ButtonType.OK);alert.setHeaderText("StockPilot");alert.showAndWait();});}
}
