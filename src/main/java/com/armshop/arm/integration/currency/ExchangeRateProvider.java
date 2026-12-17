package com.armshop.arm.integration.currency;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

public interface ExchangeRateProvider {

    Optional<Map<String, BigDecimal>> fetchLatestRates(String baseCurrency);

    String sourceName();
}
