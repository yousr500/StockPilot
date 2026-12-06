package com.stockpilot.model;

public record Supplier(long id, String name, String email, String phone, String address, boolean active) {
}
