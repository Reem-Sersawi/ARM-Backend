package com.armshop.arm.dto;

import com.armshop.arm.model.Order;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record InvoiceResponse(
        String invoiceNumber,
        Long orderId,
        LocalDateTime issuedAt,
        Order.Status orderStatus,
        String customerName,
        String customerEmail,
        String shippingAddress,
        String phone,
        String shippingZone,
        List<OrderItemResponse> lines,
        BigDecimal subtotal,
        BigDecimal discountAmount,
        String couponCode,
        BigDecimal shippingFee,
        BigDecimal taxAmount,
        BigDecimal total,
        String currency,
        BigDecimal displayTotal,
        String displayCurrency,
        BigDecimal exchangeRate) {
}
