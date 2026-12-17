package com.armshop.arm.event;

import com.armshop.arm.model.Order;

public record OrderStatusChangedEvent(
        Long orderId,
        String invoiceNumber,
        Long userId,
        String customerName,
        String customerEmail,
        String preferredLanguage,
        boolean emailNotifications,
        Order.Status previousStatus,
        Order.Status newStatus,
        boolean stockRestored) {
}
