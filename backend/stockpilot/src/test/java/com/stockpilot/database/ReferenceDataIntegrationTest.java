package com.stockpilot.database;

import com.stockpilot.model.AuthenticatedUser;
import com.stockpilot.repository.JdbcReferenceDataRepository;
import com.stockpilot.security.SessionContext;
import com.stockpilot.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(named = "stockpilot.db.integration", matches = "true")
class ReferenceDataIntegrationTest {
    private ConnectionProvider connectionProvider;
    private TransactionManager transactions;
    private ReferenceDataService service;

    @BeforeEach void initialize() throws Exception {
        DatabaseConfig config=DatabaseConfig.load(); connectionProvider=new DriverManagerConnectionProvider(config);
        transactions=new TransactionManager(connectionProvider);
        new DatabaseInitializer(connectionProvider,transactions).initialize();
        SessionContext session=new SessionContext();
        session.signIn(new AuthenticatedUser(1,"integration","Integration","User",Set.of("ADMIN"),Set.of(
                "CATEGORY_VIEW","CATEGORY_CREATE","CATEGORY_EDIT","CATEGORY_DEACTIVATE",
                "PRODUCT_VIEW","PRODUCT_CREATE","PRODUCT_EDIT","PRODUCT_DEACTIVATE",
                "SUPPLIER_VIEW","SUPPLIER_CREATE","SUPPLIER_EDIT","SUPPLIER_DEACTIVATE",
                "WAREHOUSE_VIEW","WAREHOUSE_CREATE","WAREHOUSE_EDIT","WAREHOUSE_DEACTIVATE")));
        service=new ReferenceDataService(new JdbcReferenceDataRepository(connectionProvider),connectionProvider,transactions,session);
    }

    @Test void persistsSearchesEditsAndDeactivatesAllReferenceTypes() throws Exception {
        String suffix=UUID.randomUUID().toString().replace("-", "").substring(0,10);
        String sku="T"+suffix, code="W"+suffix, supplierName="Vendor "+suffix, categoryName="Category "+suffix;
        long categoryId=0, productId=0, supplierId=0, warehouseId=0;
        try {
            categoryId=service.saveCategory(null,new CategoryInput(null,categoryName,"Integration"));
            long categoryKey=categoryId;
            productId=service.saveProduct(null,new ProductInput(sku,null,"Product "+suffix,"Integration",categoryKey,new BigDecimal("12.500")));
            supplierId=service.saveSupplier(null,new SupplierInput(supplierName,"vendor@example.invalid","555-0100","Test address"));
            warehouseId=service.saveWarehouse(null,new WarehouseInput(code,"Warehouse "+suffix,"Test address"));
            long warehouseKey=warehouseId;
            assertEquals(productId,service.products(sku,false).getFirst().id());
            assertEquals(supplierId,service.suppliers(supplierName,false).getFirst().id());
            assertEquals(warehouseId,service.warehouses(code,false).getFirst().id());
            assertThrows(ReferenceDataException.class,()->service.saveProduct(null,
                    new ProductInput(sku,null,"Duplicate",null,categoryKey,new BigDecimal("1.000"))));
            service.saveWarehouse(warehouseId,new WarehouseInput(code,"Updated "+suffix,"Test address"));
            assertTrue(service.warehouses("Updated "+suffix,false).stream().anyMatch(w->w.id()==warehouseKey));
            service.setActive("product",productId,false);
            assertTrue(service.products(sku,false).isEmpty());
            assertFalse(service.products(sku,true).getFirst().active());
        } finally {
            try(Connection c=connectionProvider.getConnection()) {
                delete(c,"products","sku",sku); delete(c,"suppliers","name",supplierName); delete(c,"warehouses","code",code);
                delete(c,"categories","id",categoryId);
            }
        }
    }

    private static void delete(Connection c,String table,String column,Object value)throws Exception {
        if(value==null || value.equals(0L))return;
        try(PreparedStatement s=c.prepareStatement("DELETE FROM "+table+" WHERE "+column+"=?")){s.setObject(1,value);s.executeUpdate();}
    }
}
