package com.stockpilot.repository;

import com.stockpilot.model.Category;
import com.stockpilot.model.Product;
import com.stockpilot.model.Supplier;
import com.stockpilot.model.Warehouse;
import com.stockpilot.service.CategoryInput;
import com.stockpilot.service.ProductInput;
import com.stockpilot.service.SupplierInput;
import com.stockpilot.service.WarehouseInput;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public interface ReferenceDataRepository {
    List<Category> categories(Connection connection, String search, boolean includeInactive) throws SQLException;
    List<Product> products(Connection connection, String search, boolean includeInactive) throws SQLException;
    List<Supplier> suppliers(Connection connection, String search, boolean includeInactive) throws SQLException;
    List<Warehouse> warehouses(Connection connection, String search, boolean includeInactive) throws SQLException;
    long saveCategory(Connection connection, Long id, CategoryInput input) throws SQLException;
    long saveProduct(Connection connection, Long id, ProductInput input) throws SQLException;
    long saveSupplier(Connection connection, Long id, SupplierInput input) throws SQLException;
    long saveWarehouse(Connection connection, Long id, WarehouseInput input) throws SQLException;
    void setActive(Connection connection, String entity, long id, boolean active) throws SQLException;
    boolean categoryExists(Connection connection, long id, boolean active) throws SQLException;
    boolean categoryCycle(Connection connection, long id, long parentId) throws SQLException;
}
