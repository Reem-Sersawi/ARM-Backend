package com.armshop.arm.dto;

import java.math.BigDecimal;

public record ConversionResponse(
        BigDecimal amount,
        String from,
        BigDecimal convertedAmount,
        String to,
        BigDecimal rate,
        boolean converted) {
}
