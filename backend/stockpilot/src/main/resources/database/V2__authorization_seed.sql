INSERT IGNORE INTO roles (name, description) VALUES
    ('ADMIN', 'Full application access'),
    ('MANAGER', 'Manages reference data and supervises operations'),
    ('STOCK_EMPLOYEE', 'Handles stock operations'),
    ('SALES_EMPLOYEE', 'Handles sales operations');

INSERT IGNORE INTO permissions (code, description) VALUES
    ('DASHBOARD_VIEW', 'View the dashboard'),
    ('PRODUCT_VIEW', 'View products'),
    ('PRODUCT_CREATE', 'Create products'),
    ('PRODUCT_EDIT', 'Edit products'),
    ('PRODUCT_DEACTIVATE', 'Deactivate products'),
    ('CATEGORY_VIEW', 'View categories'),
    ('CATEGORY_CREATE', 'Create categories'),
    ('CATEGORY_EDIT', 'Edit categories'),
    ('CATEGORY_DEACTIVATE', 'Deactivate categories'),
    ('SUPPLIER_VIEW', 'View suppliers'),
    ('SUPPLIER_CREATE', 'Create suppliers'),
    ('SUPPLIER_EDIT', 'Edit suppliers'),
    ('SUPPLIER_DEACTIVATE', 'Deactivate suppliers'),
    ('CUSTOMER_VIEW', 'View customers'),
    ('WAREHOUSE_VIEW', 'View warehouses'),
    ('WAREHOUSE_CREATE', 'Create warehouses'),
    ('WAREHOUSE_EDIT', 'Edit warehouses'),
    ('WAREHOUSE_DEACTIVATE', 'Deactivate warehouses'),
    ('USER_VIEW', 'View users'),
    ('USER_MANAGE', 'Manage user accounts'),
    ('ROLE_MANAGE', 'Manage roles and permissions'),
    ('INVENTORY_VIEW', 'View inventory'),
    ('MOVEMENT_VIEW', 'View stock movements'),
    ('TRANSFER_VIEW', 'View stock transfers'),
    ('STOCKTAKE_VIEW', 'View stocktakes'),
    ('PURCHASE_ORDER_VIEW', 'View purchase orders'),
    ('GOODS_RECEIPT_VIEW', 'View goods receipts'),
    ('SALE_VIEW', 'View sales'),
    ('SALE_CREATE', 'Create sales'),
    ('SALE_COMPLETE', 'Complete sales'),
    ('INVOICE_VIEW', 'View invoices'),
    ('RETURN_VIEW', 'View returns'),
    ('REPORT_VIEW', 'View reports'),
    ('ACTIVITY_LOG_VIEW', 'View the activity log');

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM roles role_row
CROSS JOIN permissions permission_row
WHERE role_row.name = 'ADMIN';

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM roles role_row
JOIN permissions permission_row
  ON permission_row.code IN (
      'DASHBOARD_VIEW', 'PRODUCT_VIEW', 'PRODUCT_CREATE', 'PRODUCT_EDIT', 'PRODUCT_DEACTIVATE',
      'CATEGORY_VIEW', 'CATEGORY_CREATE', 'CATEGORY_EDIT', 'CATEGORY_DEACTIVATE',
      'SUPPLIER_VIEW', 'SUPPLIER_CREATE', 'SUPPLIER_EDIT', 'SUPPLIER_DEACTIVATE',
      'CUSTOMER_VIEW', 'WAREHOUSE_VIEW', 'WAREHOUSE_CREATE', 'WAREHOUSE_EDIT', 'WAREHOUSE_DEACTIVATE',
      'USER_VIEW', 'INVENTORY_VIEW', 'MOVEMENT_VIEW', 'TRANSFER_VIEW', 'STOCKTAKE_VIEW',
      'PURCHASE_ORDER_VIEW', 'GOODS_RECEIPT_VIEW', 'SALE_VIEW', 'INVOICE_VIEW', 'RETURN_VIEW',
      'REPORT_VIEW', 'ACTIVITY_LOG_VIEW'
  )
WHERE role_row.name = 'MANAGER';

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM roles role_row
JOIN permissions permission_row
  ON permission_row.code IN (
      'DASHBOARD_VIEW', 'PRODUCT_VIEW', 'CATEGORY_VIEW', 'SUPPLIER_VIEW', 'WAREHOUSE_VIEW',
      'INVENTORY_VIEW', 'MOVEMENT_VIEW', 'TRANSFER_VIEW', 'STOCKTAKE_VIEW', 'GOODS_RECEIPT_VIEW'
  )
WHERE role_row.name = 'STOCK_EMPLOYEE';

INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT role_row.id, permission_row.id
FROM roles role_row
JOIN permissions permission_row
  ON permission_row.code IN (
      'DASHBOARD_VIEW', 'PRODUCT_VIEW', 'CUSTOMER_VIEW', 'WAREHOUSE_VIEW', 'INVENTORY_VIEW',
      'SALE_VIEW', 'SALE_CREATE', 'SALE_COMPLETE', 'INVOICE_VIEW', 'RETURN_VIEW'
  )
WHERE role_row.name = 'SALES_EMPLOYEE';
