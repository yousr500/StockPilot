package com.stockpilot.repository;

import com.stockpilot.database.ConnectionProvider;
import com.stockpilot.model.Category;
import com.stockpilot.model.Product;
import com.stockpilot.model.Supplier;
import com.stockpilot.model.Warehouse;
import com.stockpilot.service.CategoryInput;
import com.stockpilot.service.ProductInput;
import com.stockpilot.service.SupplierInput;
import com.stockpilot.service.WarehouseInput;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class JdbcReferenceDataRepository implements ReferenceDataRepository {
    private final ConnectionProvider connections;
    public JdbcReferenceDataRepository(ConnectionProvider connections) { this.connections = connections; }

    private Connection open() throws SQLException { return connections.getConnection(); }
    private static String pattern(String search) { return "%" + (search == null ? "" : search.trim()) + "%"; }

    @Override public List<Category> categories(Connection c, String search, boolean all) throws SQLException {
        String sql = "SELECT c.id,c.parent_id,p.name parent_name,c.name,c.description,c.active FROM categories c LEFT JOIN categories p ON p.id=c.parent_id WHERE (? OR c.active=TRUE) AND (c.name LIKE ? OR COALESCE(c.description,'') LIKE ?) ORDER BY c.name";
        try (PreparedStatement s=c.prepareStatement(sql)) { s.setBoolean(1,all); s.setString(2,pattern(search)); s.setString(3,pattern(search)); try(ResultSet r=s.executeQuery()){ List<Category> out=new ArrayList<>(); while(r.next()){ long pid=r.getLong("parent_id"); out.add(new Category(r.getLong("id"),r.wasNull()?null:pid,r.getString("parent_name"),r.getString("name"),r.getString("description"),r.getBoolean("active"))); } return out; } }
    }
    @Override public List<Product> products(Connection c,String search,boolean all)throws SQLException {
        String sql="SELECT p.id,p.sku,p.barcode,p.name,p.description,p.category_id,c.name category_name,p.sale_price,p.active FROM products p JOIN categories c ON c.id=p.category_id WHERE (? OR p.active=TRUE) AND (p.sku LIKE ? OR COALESCE(p.barcode,'') LIKE ? OR p.name LIKE ?) ORDER BY p.name";
        try(PreparedStatement s=c.prepareStatement(sql)){s.setBoolean(1,all);for(int i=2;i<=4;i++)s.setString(i,pattern(search));try(ResultSet r=s.executeQuery()){List<Product> out=new ArrayList<>();while(r.next())out.add(new Product(r.getLong("id"),r.getString("sku"),r.getString("barcode"),r.getString("name"),r.getString("description"),r.getLong("category_id"),r.getString("category_name"),r.getBigDecimal("sale_price"),r.getBoolean("active")));return out;}}
    }
    @Override public List<Supplier> suppliers(Connection c,String search,boolean all)throws SQLException {
        try(PreparedStatement s=c.prepareStatement("SELECT id,name,email,phone,address,active FROM suppliers WHERE (? OR active=TRUE) AND (name LIKE ? OR COALESCE(email,'') LIKE ? OR COALESCE(phone,'') LIKE ?) ORDER BY name")){s.setBoolean(1,all);for(int i=2;i<=4;i++)s.setString(i,pattern(search));try(ResultSet r=s.executeQuery()){List<Supplier> out=new ArrayList<>();while(r.next())out.add(new Supplier(r.getLong("id"),r.getString("name"),r.getString("email"),r.getString("phone"),r.getString("address"),r.getBoolean("active")));return out;}}
    }
    @Override public List<Warehouse> warehouses(Connection c,String search,boolean all)throws SQLException {
        try(PreparedStatement s=c.prepareStatement("SELECT id,code,name,address,active FROM warehouses WHERE (? OR active=TRUE) AND (code LIKE ? OR name LIKE ?) ORDER BY name")){s.setBoolean(1,all);s.setString(2,pattern(search));s.setString(3,pattern(search));try(ResultSet r=s.executeQuery()){List<Warehouse> out=new ArrayList<>();while(r.next())out.add(new Warehouse(r.getLong("id"),r.getString("code"),r.getString("name"),r.getString("address"),r.getBoolean("active")));return out;}}
    }
    private long save(Connection c,Long id,String table,String[] columns,Object[] values)throws SQLException{
        if(id==null){String cols=String.join(",",columns);String marks=String.join(",",java.util.Collections.nCopies(columns.length,"?"));try(PreparedStatement s=c.prepareStatement("INSERT INTO "+table+" ("+cols+") VALUES ("+marks+")",Statement.RETURN_GENERATED_KEYS)){bind(s,values);s.executeUpdate();try(ResultSet k=s.getGeneratedKeys()){if(!k.next())throw new SQLException("Insert returned no identifier.");return k.getLong(1);}}}
        String assignments=String.join(",",java.util.Arrays.stream(columns).map(x->x+"=?").toList());try(PreparedStatement s=c.prepareStatement("UPDATE "+table+" SET "+assignments+" WHERE id=?")){bind(s,values);s.setLong(values.length+1,id);if(s.executeUpdate()!=1)throw new SQLException("The requested record no longer exists.");return id;}
    }
    private void bind(PreparedStatement s,Object[] values)throws SQLException{for(int i=0;i<values.length;i++)s.setObject(i+1,values[i]);}
    @Override public long saveCategory(Connection c,Long id,CategoryInput x)throws SQLException{return save(c,id,"categories",new String[]{"parent_id","name","description"},new Object[]{x.parentId(),x.name(),x.description()});}
    @Override public long saveProduct(Connection c,Long id,ProductInput x)throws SQLException{return save(c,id,"products",new String[]{"sku","barcode","name","description","category_id","sale_price"},new Object[]{x.sku(),x.barcode(),x.name(),x.description(),x.categoryId(),x.salePrice()});}
    @Override public long saveSupplier(Connection c,Long id,SupplierInput x)throws SQLException{return save(c,id,"suppliers",new String[]{"name","email","phone","address"},new Object[]{x.name(),x.email(),x.phone(),x.address()});}
    @Override public long saveWarehouse(Connection c,Long id,WarehouseInput x)throws SQLException{return save(c,id,"warehouses",new String[]{"code","name","address"},new Object[]{x.code(),x.name(),x.address()});}
    @Override public void setActive(Connection c,String entity,long id,boolean active)throws SQLException{String table=switch(entity){case "category"->"categories";case "product"->"products";case "supplier"->"suppliers";case "warehouse"->"warehouses";default->throw new IllegalArgumentException("Unknown entity");};try(PreparedStatement s=c.prepareStatement("UPDATE "+table+" SET active=? WHERE id=?")){s.setBoolean(1,active);s.setLong(2,id);if(s.executeUpdate()!=1)throw new SQLException("The requested record no longer exists.");}}
    @Override public boolean categoryExists(Connection c,long id,boolean active)throws SQLException{try(PreparedStatement s=c.prepareStatement("SELECT 1 FROM categories WHERE id=? AND (?=FALSE OR active=TRUE)")){s.setLong(1,id);s.setBoolean(2,active);try(ResultSet r=s.executeQuery()){return r.next();}}}
    @Override public boolean categoryCycle(Connection c,long id,long parentId)throws SQLException{try(PreparedStatement s=c.prepareStatement("WITH RECURSIVE descendants(id) AS (SELECT ? UNION ALL SELECT c.id FROM categories c JOIN descendants d ON c.parent_id=d.id) SELECT 1 FROM descendants WHERE id=?")){s.setLong(1,id);s.setLong(2,parentId);try(ResultSet r=s.executeQuery()){return r.next();}}}
}
