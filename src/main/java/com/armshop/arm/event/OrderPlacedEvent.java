package com.armshop.arm.event;

import java.math.BigDecimal;

public record OrderPlacedEvent(
        Long orderId,
        String invoiceNumber,
        Long userId,
        String customerName,
        String customerEmail,
        String preferredLanguage,
        boolean emailNotifications,
        int itemCount,
        BigDecimal total,
        String currency) {
}
