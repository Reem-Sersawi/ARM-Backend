package com.armshop.arm.integration.notification;

public record NotificationMessage(
        NotificationAudience audience,
        String recipient,
        String subject,
        String body) {
}
