package com.armshop.arm.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

public record CurrencyRatesResponse(
        String base,
        Map<String, BigDecimal> rates,
        boolean live,
        Instant fetchedAt,
        String source) {
}
