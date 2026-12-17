package com.armshop.arm.dto;

import com.armshop.arm.model.Order;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(
        Long id,
        String invoiceNumber,
        Long userId,
        String customerName,
        String customerEmail,
        Order.Status status,
        BigDecimal subtotal,
        BigDecimal discountAmount,
        String couponCode,
        BigDecimal shippingFee,
        BigDecimal taxAmount,
        BigDecimal totalAmount,
        String currency,
        String shippingZone,
        String shippingAddress,
        String phone,
        LocalDateTime createdAt,
        List<OrderItemResponse> items) {

    public static OrderResponse from(Order order, List<OrderItemResponse> items, String currency) {
        BigDecimal subtotal = order.getSubtotal() != null
                ? order.getSubtotal()
                : order.getTotalAmount();

        return new OrderResponse(
                order.getId(),
                order.getInvoiceNumber(),
                order.getUser().getId(),
                order.getUser().getFullName(),
                order.getUser().getEmail(),
                order.getStatus(),
                subtotal,
                zeroIfNull(order.getDiscountAmount()),
                order.getCouponCode(),
                zeroIfNull(order.getShippingFee()),
                zeroIfNull(order.getTaxAmount()),
                order.getTotalAmount(),
                currency,
                order.getShippingZone(),
                order.getShippingAddress(),
                order.getPhone(),
                order.getCreatedAt(),
                items);
    }

    private static BigDecimal zeroIfNull(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }
}
