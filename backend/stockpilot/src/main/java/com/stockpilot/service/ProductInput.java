package com.stockpilot.service;

import java.math.BigDecimal;

public record ProductInput(String sku, String barcode, String name, String description,
                           long categoryId, BigDecimal salePrice) {
}
