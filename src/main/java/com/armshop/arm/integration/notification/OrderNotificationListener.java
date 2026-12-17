package com.armshop.arm.integration.notification;

import com.armshop.arm.event.LowStockEvent;
import com.armshop.arm.event.OrderPlacedEvent;
import com.armshop.arm.event.OrderStatusChangedEvent;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class OrderNotificationListener {

    private final NotificationService notificationService;

    public OrderNotificationListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderPlaced(OrderPlacedEvent event) {
        if (event.emailNotifications()) {
            notificationService.dispatch(NotificationTemplates.orderConfirmation(event));
        }
        notificationService.dispatch(NotificationTemplates.newOrderForStaff(event));
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderStatusChanged(OrderStatusChangedEvent event) {
        if (event.emailNotifications()) {
            notificationService.dispatch(NotificationTemplates.statusChanged(event));
        }
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onLowStock(LowStockEvent event) {
        notificationService.dispatch(NotificationTemplates.lowStock(event));
    }
}
