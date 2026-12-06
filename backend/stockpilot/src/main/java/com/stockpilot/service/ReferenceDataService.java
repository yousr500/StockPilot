package com.stockpilot.service;

import com.stockpilot.database.ConnectionProvider;
import com.stockpilot.database.TransactionManager;
import com.stockpilot.model.*;
import com.stockpilot.repository.ReferenceDataRepository;
import com.stockpilot.security.PermissionService;
import com.stockpilot.security.SessionContext;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public class ReferenceDataService {
    private final ReferenceDataRepository repository;
    private final ConnectionProvider connections;
    private final TransactionManager transactions;
    private final SessionContext session;
    private final PermissionService permissions = new PermissionService();

    public ReferenceDataService(ReferenceDataRepository repository, ConnectionProvider connections,
                                TransactionManager transactions, SessionContext session) {
        this.repository=repository; this.connections=connections; this.transactions=transactions; this.session=session;
    }
    private void authorize(String code){permissions.requirePermission(session.currentUser().orElse(null),code);}
    @FunctionalInterface private interface SqlRead<T>{T apply(Connection c)throws SQLException;}
    private <T>T read(SqlRead<T> operation){try(Connection c=connections.getConnection()){return operation.apply(c);}catch(SQLException e){throw new DatabaseAccessException("The database could not complete the request. Check the connection and try again.",e);}}
    private long write(SqlSave action){try{return transactions.execute(action::run);}catch(SQLException e){if("23000".equals(e.getSQLState()))throw new ReferenceDataException("A record with one of these unique values already exists, or the selected relationship is invalid.",e);throw new DatabaseAccessException("The database could not save the record. Check the connection and try again.",e);}}
    @FunctionalInterface private interface SqlSave{long run(Connection c)throws SQLException;}
    private static String required(String value,String label,int max){String x=value==null?"":value.trim();if(x.isEmpty())throw new ReferenceDataException(label+" is required.");if(x.length()>max)throw new ReferenceDataException(label+" must be no longer than "+max+" characters.");return x;}
    private static String optional(String value,String label,int max){String x=value==null?"":value.trim();if(x.length()>max)throw new ReferenceDataException(label+" must be no longer than "+max+" characters.");return x.isEmpty()?null:x;}
    private static void email(String value){if(value!=null&&!value.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))throw new ReferenceDataException("Enter a valid email address.");}
    public List<Category> categories(String q,boolean all){authorize("CATEGORY_VIEW");return read(c->repository.categories(c,q,all));}
    public List<Product> products(String q,boolean all){authorize("PRODUCT_VIEW");return read(c->repository.products(c,q,all));}
    public List<Supplier> suppliers(String q,boolean all){authorize("SUPPLIER_VIEW");return read(c->repository.suppliers(c,q,all));}
    public List<Warehouse> warehouses(String q,boolean all){authorize("WAREHOUSE_VIEW");return read(c->repository.warehouses(c,q,all));}
    public long saveCategory(Long id,CategoryInput x){authorize(id==null?"CATEGORY_CREATE":"CATEGORY_EDIT");String name=required(x.name(),"Category name",100);String desc=optional(x.description(),"Description",5000);if(x.parentId()!=null)read(c->{try{if(!repository.categoryExists(c,x.parentId(),true))throw new ReferenceDataException("Choose an active parent category.");if(id!=null&&repository.categoryCycle(c,id,x.parentId()))throw new ReferenceDataException("A category cannot be its own ancestor.");return null;}catch(SQLException e){throw new DatabaseAccessException("Could not validate the category relationship.",e);}});CategoryInput clean=new CategoryInput(x.parentId(),name,desc);return write(c->repository.saveCategory(c,id,clean));}
    public long saveProduct(Long id,ProductInput x){authorize(id==null?"PRODUCT_CREATE":"PRODUCT_EDIT");String sku=required(x.sku(),"SKU",50);String barcode=optional(x.barcode(),"Barcode",80);String name=required(x.name(),"Product name",150);String desc=optional(x.description(),"Description",5000);if(x.categoryId()<=0)throw new ReferenceDataException("Choose a category.");if(x.salePrice()==null||x.salePrice().signum()<0||x.salePrice().scale()>3||x.salePrice().precision()>12)throw new ReferenceDataException("Sale price must be zero or greater and have no more than 3 decimal places.");read(c->{try{if(!repository.categoryExists(c,x.categoryId(),true))throw new ReferenceDataException("Choose an active category.");return null;}catch(SQLException e){throw new DatabaseAccessException("Could not validate the product category.",e);}});return write(c->repository.saveProduct(c,id,new ProductInput(sku,barcode,name,desc,x.categoryId(),x.salePrice().stripTrailingZeros().scale()<0?x.salePrice().setScale(0):x.salePrice())));}
    public long saveSupplier(Long id,SupplierInput x){authorize(id==null?"SUPPLIER_CREATE":"SUPPLIER_EDIT");String name=required(x.name(),"Supplier name",150);String email=optional(x.email(),"Email",254);email(email);SupplierInput clean=new SupplierInput(name,email,optional(x.phone(),"Phone",40),optional(x.address(),"Address",5000));return write(c->repository.saveSupplier(c,id,clean));}
    public long saveWarehouse(Long id,WarehouseInput x){authorize(id==null?"WAREHOUSE_CREATE":"WAREHOUSE_EDIT");WarehouseInput clean=new WarehouseInput(required(x.code(),"Warehouse code",30),required(x.name(),"Warehouse name",120),optional(x.address(),"Address",5000));return write(c->repository.saveWarehouse(c,id,clean));}
    public void setActive(String entity,long id,boolean active){authorize(entity.toUpperCase()+"_DEACTIVATE");try{transactions.execute(c->{repository.setActive(c,entity,id,active);return null;});}catch(SQLException e){throw new DatabaseAccessException("The record could not be updated. It may still be referenced by another record.",e);}}
}
