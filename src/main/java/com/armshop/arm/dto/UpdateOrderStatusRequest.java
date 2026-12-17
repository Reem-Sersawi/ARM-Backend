package com.armshop.arm.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import com.armshop.arm.model.Order;

import jakarta.validation.constraints.NotNull;

@JsonIgnoreProperties(ignoreUnknown = true)
public record UpdateOrderStatusRequest(
        @NotNull(message = "Order status is required")
        Order.Status status) {
}
