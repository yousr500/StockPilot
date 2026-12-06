package com.stockpilot.service;

public class ReferenceDataException extends RuntimeException {
    public ReferenceDataException(String message) {
        super(message);
    }

    public ReferenceDataException(String message, Throwable cause) {
        super(message, cause);
    }
}
