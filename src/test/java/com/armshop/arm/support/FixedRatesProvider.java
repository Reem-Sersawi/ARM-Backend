package com.armshop.arm.support;

import com.armshop.arm.integration.currency.ExchangeRateProvider;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

public class FixedRatesProvider implements ExchangeRateProvider {

    private final Map<String, BigDecimal> rates;
    private int calls;

    public FixedRatesProvider(Map<String, BigDecimal> rates) {
        this.rates = rates;
    }

    public static FixedRatesProvider unavailable() {
        return new FixedRatesProvider(null);
    }

    @Override
    public Optional<Map<String, BigDecimal>> fetchLatestRates(String baseCurrency) {
        calls++;
        return Optional.ofNullable(rates);
    }

    @Override
    public String sourceName() {
        return "test";
    }

    public int getCalls() {
        return calls;
    }
}
