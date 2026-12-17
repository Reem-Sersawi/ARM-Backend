package com.armshop.arm.integration.notification;

import com.armshop.arm.event.LowStockEvent;
import com.armshop.arm.event.OrderPlacedEvent;
import com.armshop.arm.event.OrderStatusChangedEvent;
import com.armshop.arm.model.Order;

public final class NotificationTemplates {

    private NotificationTemplates() {
    }

    public static NotificationMessage orderConfirmation(OrderPlacedEvent event) {
        boolean arabic = "ar".equals(event.preferredLanguage());

        String subject = arabic
                ? "تأكيد طلبك " + event.invoiceNumber()
                : "Your order " + event.invoiceNumber() + " is confirmed";

        String body = arabic
                ? "مرحبًا " + event.customerName() + "،\n\n"
                  + "شكرًا لطلبك من ARM Watches.\n"
                  + "رقم الفاتورة: " + event.invoiceNumber() + "\n"
                  + "عدد المنتجات: " + event.itemCount() + "\n"
                  + "الإجمالي: " + event.total() + " " + event.currency() + "\n\n"
                  + "سنبلغك عند تغيّر حالة الطلب."
                : "Hello " + event.customerName() + ",\n\n"
                  + "Thank you for your order at ARM Watches.\n"
                  + "Invoice number: " + event.invoiceNumber() + "\n"
                  + "Items: " + event.itemCount() + "\n"
                  + "Total: " + event.total() + " " + event.currency() + "\n\n"
                  + "We will let you know when the order status changes.";

        return new NotificationMessage(
                NotificationAudience.CUSTOMER, event.customerEmail(), subject, body);
    }

    public static NotificationMessage newOrderForStaff(OrderPlacedEvent event) {
        String body = "New order " + event.invoiceNumber()
                + " from " + event.customerName()
                + " - " + event.itemCount() + " item(s), total "
                + event.total() + " " + event.currency();

        return new NotificationMessage(
                NotificationAudience.STAFF, null, "New order " + event.invoiceNumber(), body);
    }

    public static NotificationMessage statusChanged(OrderStatusChangedEvent event) {
        boolean arabic = "ar".equals(event.preferredLanguage());

        String subject = arabic
                ? "تحديث حالة الطلب " + event.invoiceNumber()
                : "Order " + event.invoiceNumber() + " is now " + event.newStatus();

        String body = arabic
                ? "مرحبًا " + event.customerName() + "،\n\n"
                  + "تغيّرت حالة طلبك " + event.invoiceNumber()
                  + " إلى: " + arabicStatus(event.newStatus()) + "."
                : "Hello " + event.customerName() + ",\n\n"
                  + "Your order " + event.invoiceNumber()
                  + " status changed from " + event.previousStatus()
                  + " to " + event.newStatus() + ".";

        return new NotificationMessage(
                NotificationAudience.CUSTOMER, event.customerEmail(), subject, body);
    }

    public static NotificationMessage lowStock(LowStockEvent event) {
        String body = "Low stock: \"" + event.productName() + "\" (ID " + event.productId()
                + ") has only " + event.remainingQuantity() + " unit(s) left.";

        return new NotificationMessage(
                NotificationAudience.STAFF, null, "Low stock alert", body);
    }

    private static String arabicStatus(Order.Status status) {
        return switch (status) {
            case PENDING -> "قيد الانتظار";
            case CONFIRMED -> "مؤكد";
            case SHIPPED -> "تم الشحن";
            case DELIVERED -> "تم التسليم";
            case CANCELLED -> "ملغي";
        };
    }
}
