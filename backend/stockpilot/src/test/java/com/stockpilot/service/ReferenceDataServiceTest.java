package com.stockpilot.service;

import com.stockpilot.security.SessionContext;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertThrows;

class ReferenceDataServiceTest {
    private ReferenceDataService service(SessionContext session) {
        return new ReferenceDataService(null, null, null, session);
    }

    @Test
    void requiresAuthenticatedPermissionBeforeAccessingTheRepository() {
        assertThrows(com.stockpilot.security.AccessDeniedException.class,
                () -> service(new SessionContext()).products("", false));
    }

    @Test
    void validatesRequiredWarehouseValuesBeforeDatabaseAccess() {
        SessionContext session = new SessionContext();
        session.signIn(new com.stockpilot.model.AuthenticatedUser(1, "manager", "Alex", "Morgan",
                java.util.Set.of("MANAGER"), java.util.Set.of("WAREHOUSE_CREATE")));
        assertThrows(ReferenceDataException.class,
                () -> service(session).saveWarehouse(null, new WarehouseInput(" ", "Main", null)));
    }

    @Test
    void rejectsNegativeAndOverPrecisionProductPrices() {
        SessionContext session = new SessionContext();
        session.signIn(new com.stockpilot.model.AuthenticatedUser(1, "manager", "Alex", "Morgan",
                java.util.Set.of("MANAGER"), java.util.Set.of("PRODUCT_CREATE")));
        ReferenceDataService service = service(session);
        assertThrows(ReferenceDataException.class, () -> service.saveProduct(null,
                new ProductInput("SKU", null, "Item", null, 1, new BigDecimal("-0.01"))));
        assertThrows(ReferenceDataException.class, () -> service.saveProduct(null,
                new ProductInput("SKU", null, "Item", null, 1, new BigDecimal("1.0001"))));
    }

    @Test
    void validatesSupplierEmailBeforeDatabaseAccess() {
        SessionContext session = new SessionContext();
        session.signIn(new com.stockpilot.model.AuthenticatedUser(1, "manager", "Alex", "Morgan",
                java.util.Set.of("MANAGER"), java.util.Set.of("SUPPLIER_CREATE")));
        assertThrows(ReferenceDataException.class,
                () -> service(session).saveSupplier(null, new SupplierInput("Vendor", "not-an-email", null, null)));
    }
}
