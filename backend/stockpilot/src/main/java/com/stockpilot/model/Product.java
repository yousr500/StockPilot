package com.stockpilot.model;

import java.math.BigDecimal;

public record Product(long id, String sku, String barcode, String name, String description,
                      long categoryId, String categoryName, BigDecimal salePrice, boolean active) {
}
