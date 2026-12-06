package com.stockpilot.model;

public record Category(long id, Long parentId, String parentName, String name, String description, boolean active) {
}
