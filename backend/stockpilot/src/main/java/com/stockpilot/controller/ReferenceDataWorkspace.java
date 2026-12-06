package com.stockpilot.controller;

import com.stockpilot.model.*;
import com.stockpilot.security.SessionContext;
import com.stockpilot.service.*;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Function;

/** Builds the shared English-language workspace for Sprint 1 reference data. */
public final class ReferenceDataWorkspace {
    public enum Area { PRODUCTS, CATEGORIES, SUPPLIERS, WAREHOUSES }
    private final Area area;
    private final ReferenceDataService service;
    private final SessionContext session;
    private final VBox root = new VBox(16);
    private final TextField search = new TextField();
    private final CheckBox includeInactive = new CheckBox("Show inactive records");
    private final TableView<Object> table = new TableView<>();
    private final Label status = new Label();
    private final Button create = new Button("New " );

    public ReferenceDataWorkspace(Area area, ReferenceDataService service, SessionContext session) {
        this.area=area; this.service=service; this.session=session;
        build(); refresh();
    }
    public Node node() { return root; }
    private String entity(){return switch(area){case PRODUCTS->"product";case CATEGORIES->"category";case SUPPLIERS->"supplier";case WAREHOUSES->"warehouse";};}
    private String title(){return switch(area){case PRODUCTS->"Products";case CATEGORIES->"Categories";case SUPPLIERS->"Suppliers";case WAREHOUSES->"Warehouses";};}
    private void build(){
        root.setPadding(new Insets(4));
        Label heading=new Label(title()); heading.getStyleClass().add("workspace-heading");
        Label subheading=new Label("Create, search, update, and deactivate reference data."); subheading.getStyleClass().add("text-secondary");
        VBox titleBlock=new VBox(4,heading,subheading);
        search.setPromptText("Search " + title().toLowerCase()); search.setAccessibleText("Search " + title().toLowerCase());
        search.setOnAction(e->refresh());
        create.setText("New " + singular()); create.getStyleClass().add("primary-button"); create.setOnAction(e->edit(null));
        create.setVisible(session.hasPermission(permission("CREATE"))); create.setManaged(create.isVisible());
        Button searchButton=new Button("Search"); searchButton.setOnAction(e->refresh());
        HBox toolbar=new HBox(10,search,searchButton,includeInactive,create); toolbar.setAlignment(javafx.geometry.Pos.CENTER_LEFT); HBox.setHgrow(search,Priority.ALWAYS);
        includeInactive.setOnAction(e->refresh());
        configureColumns(); table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN); table.setPlaceholder(new Label("No " + title().toLowerCase() + " found.")); VBox.setVgrow(table,Priority.ALWAYS);
        status.getStyleClass().add("text-secondary"); root.getChildren().addAll(titleBlock,toolbar,table,status);
    }
    private String singular(){return switch(area){case PRODUCTS->"Product";case CATEGORIES->"Category";case SUPPLIERS->"Supplier";case WAREHOUSES->"Warehouse";};}
    private String permission(String action){return entity().toUpperCase()+"_"+action;}
    private void configureColumns(){
        switch(area){
            case PRODUCTS->{column("SKU",x->((Product)x).sku());column("Name",x->((Product)x).name());column("Category",x->((Product)x).categoryName());column("Barcode",x->value(((Product)x).barcode()));column("Sale price",x->((Product)x).salePrice().toPlainString());column("Status",x->((Product)x).active()?"Active":"Inactive");}
            case CATEGORIES->{column("Name",x->((Category)x).name());column("Parent category",x->value(((Category)x).parentName()));column("Description",x->value(((Category)x).description()));column("Status",x->((Category)x).active()?"Active":"Inactive");}
            case SUPPLIERS->{column("Name",x->((Supplier)x).name());column("Email",x->value(((Supplier)x).email()));column("Phone",x->value(((Supplier)x).phone()));column("Address",x->value(((Supplier)x).address()));column("Status",x->((Supplier)x).active()?"Active":"Inactive");}
            case WAREHOUSES->{column("Code",x->((Warehouse)x).code());column("Name",x->((Warehouse)x).name());column("Address",x->value(((Warehouse)x).address()));column("Status",x->((Warehouse)x).active()?"Active":"Inactive");}
        }
        TableColumn<Object,Object> actions=new TableColumn<>("Actions"); actions.setCellValueFactory(x->new javafx.beans.property.ReadOnlyObjectWrapper<>(x.getValue())); actions.setCellFactory(col->new TableCell<>(){
            private final Button edit=new Button("Edit"),toggle=new Button(); private final HBox box=new HBox(6,edit,toggle);
            {edit.setOnAction(e->edit(getItem()));toggle.setOnAction(e->toggle(getItem()));}
            @Override protected void updateItem(Object item,boolean empty){super.updateItem(item,empty);if(empty||item==null){setGraphic(null);return;} boolean active=isActive(item);edit.setDisable(!session.hasPermission(permission("EDIT")));toggle.setText(active?"Deactivate":"Reactivate");toggle.setDisable(!session.hasPermission(permission("DEACTIVATE")));setGraphic(box);}
        }); table.getColumns().add(actions);
    }
    private void column(String name,Function<Object,String> text){TableColumn<Object,String> c=new TableColumn<>(name);c.setCellValueFactory(v->new SimpleStringProperty(text.apply(v.getValue())));table.getColumns().add(c);}
    private static String value(String x){return x==null?"—":x;}
    private long id(Object x){return switch(area){case PRODUCTS->((Product)x).id();case CATEGORIES->((Category)x).id();case SUPPLIERS->((Supplier)x).id();case WAREHOUSES->((Warehouse)x).id();};}
    private boolean isActive(Object x){return switch(area){case PRODUCTS->((Product)x).active();case CATEGORIES->((Category)x).active();case SUPPLIERS->((Supplier)x).active();case WAREHOUSES->((Warehouse)x).active();};}
    private void refresh(){run("Loading " + title().toLowerCase() + "...",()->{
        List<?> values=switch(area){case PRODUCTS->service.products(search.getText(),includeInactive.isSelected());case CATEGORIES->service.categories(search.getText(),includeInactive.isSelected());case SUPPLIERS->service.suppliers(search.getText(),includeInactive.isSelected());case WAREHOUSES->service.warehouses(search.getText(),includeInactive.isSelected());};
        @SuppressWarnings("unchecked") List<Object> rows=(List<Object>)values;return rows;
    },rows->{table.getItems().setAll(rows);status.setText(rows.size()+" record(s)");});}
    private void toggle(Object item){boolean active=isActive(item);Alert confirm=new Alert(Alert.AlertType.CONFIRMATION,(active?"Deactivate":"Reactivate")+" this "+singular().toLowerCase()+"?",ButtonType.CANCEL,ButtonType.OK);confirm.setHeaderText(null);confirm.showAndWait().filter(x->x==ButtonType.OK).ifPresent(x->run("Updating record...",()->{service.setActive(entity(),id(item),!active);return null;},v->refresh()));}
    private void edit(Object item){
        Dialog<Object> dialog=new Dialog<>();dialog.setTitle((item==null?"New ":"Edit ")+singular());ButtonType saveType=new ButtonType("Save",ButtonBar.ButtonData.OK_DONE);dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL,saveType);
        GridPane form=new GridPane();form.setHgap(10);form.setVgap(10);form.setPadding(new Insets(18));int row=0;
        TextField a=new TextField(),b=new TextField(),c=new TextField(),d=new TextField(),price=new TextField(); ComboBox<Category> category=new ComboBox<>(),parent=new ComboBox<>();
        Function<String,TextField> field=prompt->{TextField f=new TextField();f.setPromptText(prompt);return f;};
        switch(area){
            case PRODUCTS->{a=field.apply("SKU");b=field.apply("Barcode (optional)");c=field.apply("Product name");d=field.apply("Description");price=field.apply("Sale price");category.setPromptText("Select category");category.setConverter(categoryConverter());if(item instanceof Product p){a.setText(p.sku());b.setText(value(p.barcode()).replace("—",""));c.setText(p.name());d.setText(value(p.description()).replace("—",""));price.setText(p.salePrice().toPlainString());}int i=0;form.addRow(i++,new Label("SKU"),a);form.addRow(i++,new Label("Barcode"),b);form.addRow(i++,new Label("Name"),c);form.addRow(i++,new Label("Description"),d);form.addRow(i++,new Label("Category"),category);form.addRow(i++,new Label("Sale price"),price);}
            case CATEGORIES->{a=field.apply("Category name");b=field.apply("Description");parent.setPromptText("Select parent category (optional)");parent.setConverter(categoryConverter());Button clearParent=new Button("Clear parent");clearParent.setOnAction(e->parent.setValue(null));if(item instanceof Category p){a.setText(p.name());b.setText(value(p.description()).replace("—",""));}form.addRow(row++,new Label("Name"),a);form.addRow(row++,new Label("Parent category"),parent,clearParent);form.addRow(row,new Label("Description"),b);}
            case SUPPLIERS->{a=field.apply("Supplier name");b=field.apply("Email");c=field.apply("Phone");d=field.apply("Address");if(item instanceof Supplier p){a.setText(p.name());b.setText(value(p.email()).replace("—",""));c.setText(value(p.phone()).replace("—",""));d.setText(value(p.address()).replace("—",""));}form.addRow(0,new Label("Name"),a);form.addRow(1,new Label("Email"),b);form.addRow(2,new Label("Phone"),c);form.addRow(3,new Label("Address"),d);}
            case WAREHOUSES->{a=field.apply("Warehouse code");b=field.apply("Warehouse name");c=field.apply("Address");if(item instanceof Warehouse p){a.setText(p.code());b.setText(p.name());c.setText(value(p.address()).replace("—",""));}form.addRow(0,new Label("Code"),a);form.addRow(1,new Label("Name"),b);form.addRow(2,new Label("Address"),c);}
        }
        if(area==Area.PRODUCTS||area==Area.CATEGORIES){try{List<Category> cats=service.categories("",false);if(area==Area.PRODUCTS){category.getItems().setAll(cats);if(item instanceof Product p)cats.stream().filter(x->x.id()==p.categoryId()).findFirst().ifPresent(category::setValue);}else{parent.getItems().setAll(cats.stream().filter(x->!(item instanceof Category p)||x.id()!=p.id()).toList());parent.setConverter(new javafx.util.StringConverter<>(){public String toString(Category v){return v==null?"No parent category":v.name();}public Category fromString(String s){return null;}});if(item instanceof Category p&&p.parentId()!=null)cats.stream().filter(x->x.id()==p.parentId()).findFirst().ifPresent(parent::setValue);}}catch(RuntimeException ex){showError(ex.getMessage());return;}}
        final TextField first=a,second=b,third=c,fourth=d,priceField=price;
        dialog.getDialogPane().setContent(form);Node save=dialog.getDialogPane().lookupButton(saveType);save.addEventFilter(javafx.event.ActionEvent.ACTION,e->{try{Object result=switch(area){case PRODUCTS->{if(category.getValue()==null)throw new ReferenceDataException("Choose a category.");yield new ProductInput(first.getText(),second.getText(),third.getText(),fourth.getText(),category.getValue().id(),new BigDecimal(priceField.getText().trim()));}case CATEGORIES->new CategoryInput(parent.getValue()==null?null:parent.getValue().id(),first.getText(),second.getText());case SUPPLIERS->new SupplierInput(first.getText(),second.getText(),third.getText(),fourth.getText());case WAREHOUSES->new WarehouseInput(first.getText(),second.getText(),third.getText());};save(result,item);dialog.close();}catch(NumberFormatException ex){e.consume();showError("Enter a valid sale price.");}catch(RuntimeException ex){e.consume();showError(ex.getMessage());}});
        dialog.showAndWait();
    }
    private void save(Object input,Object item){Long recordId=item==null?null:id(item);run("Saving record...",()->{switch(area){case PRODUCTS->service.saveProduct(recordId,(ProductInput)input);case CATEGORIES->service.saveCategory(recordId,(CategoryInput)input);case SUPPLIERS->service.saveSupplier(recordId,(SupplierInput)input);case WAREHOUSES->service.saveWarehouse(recordId,(WarehouseInput)input);}return null;},v->refresh());}
    private javafx.util.StringConverter<Category> categoryConverter(){return new javafx.util.StringConverter<>(){public String toString(Category value){return value==null?"":value.name();}public Category fromString(String value){return null;}};}
    private <T>void run(String message,TaskWork<T> work,java.util.function.Consumer<T> success){status.setText(message);Task<T> task=new Task<>(){protected T call(){return work.run();}};task.setOnSucceeded(e->success.accept(task.getValue()));task.setOnFailed(e->{status.setText("Action failed.");showError(task.getException().getMessage());});Thread thread=new Thread(task,"stockpilot-reference-data");thread.setDaemon(true);thread.start();}
    @FunctionalInterface private interface TaskWork<T>{T run();}
    private void showError(String message){Platform.runLater(()->{Alert alert=new Alert(Alert.AlertType.ERROR,message==null?"The requested action could not be completed.":message,ButtonType.OK);alert.setHeaderText("StockPilot");alert.showAndWait();});}
}
