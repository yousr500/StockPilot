package com.stockpilot.service;

public interface EmailSender {
    void send(String recipient, String subject, String body);
}
