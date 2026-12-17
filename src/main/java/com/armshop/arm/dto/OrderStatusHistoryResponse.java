package com.armshop.arm.dto;

import com.armshop.arm.model.Order;
import com.armshop.arm.model.OrderStatusHistory;

import java.time.LocalDateTime;

public record OrderStatusHistoryResponse(
        Long id,
        Order.Status previousStatus,
        Order.Status newStatus,
        LocalDateTime changedAt) {

    public static OrderStatusHistoryResponse from(OrderStatusHistory history) {
        return new OrderStatusHistoryResponse(
                history.getId(),
                history.getPreviousStatus(),
                history.getNewStatus(),
                history.getChangedAt());
    }
}
