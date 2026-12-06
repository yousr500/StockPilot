package com.stockpilot.service;

public record CategoryInput(Long parentId, String name, String description) {
}
