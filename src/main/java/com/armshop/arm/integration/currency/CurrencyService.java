package com.armshop.arm.integration.currency;

import com.armshop.arm.dto.CurrencyRatesResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class CurrencyService {

    private final ExchangeRateProvider provider;
    private final String baseCurrency;
    private final Set<String> supportedCurrencies;
    private final Duration cacheTtl;

    private volatile CachedRates cache;

    private record CachedRates(Map<String, BigDecimal> rates, Instant fetchedAt) {
    }

    public CurrencyService(
            ExchangeRateProvider provider,
            @Value("${app.currency.base:USD}") String baseCurrency,
            @Value("${app.currency.supported:USD,ILS,JOD,EUR}") String supported,
            @Value("${app.currency.cache-minutes:360}") long cacheMinutes) {

        this.provider = provider;
        this.baseCurrency = baseCurrency.trim().toUpperCase();

        Set<String> codes = Arrays.stream(supported.split(","))
                .map(String::trim)
                .filter(code -> !code.isBlank())
                .map(String::toUpperCase)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        codes.add(this.baseCurrency);
        this.supportedCurrencies = Collections.unmodifiableSet(codes);

        this.cacheTtl = Duration.ofMinutes(Math.max(1, cacheMinutes));
    }

    public String baseCurrency() {
        return baseCurrency;
    }

    public Set<String> supportedCurrencies() {
        return supportedCurrencies;
    }

    public boolean isSupported(String currency) {
        return currency != null && supportedCurrencies.contains(currency.trim().toUpperCase());
    }

    public Optional<BigDecimal> rateFor(String targetCurrency) {
        if (targetCurrency == null) {
            return Optional.empty();
        }
        String target = targetCurrency.trim().toUpperCase();
        if (target.equals(baseCurrency)) {
            return Optional.of(BigDecimal.ONE);
        }
        return Optional.ofNullable(currentRates().get(target));
    }

    public Conversion convert(BigDecimal amount, String targetCurrency) {
        if (amount == null) {
            return new Conversion(null, baseCurrency, BigDecimal.ONE, false);
        }

        if (!isSupported(targetCurrency)
                || targetCurrency.trim().equalsIgnoreCase(baseCurrency)) {
            return new Conversion(amount, baseCurrency, BigDecimal.ONE, false);
        }

        String target = targetCurrency.trim().toUpperCase();

        return rateFor(target)
                .map(rate -> new Conversion(
                        amount.multiply(rate).setScale(2, RoundingMode.HALF_UP),
                        target, rate, true))
                .orElseGet(() -> new Conversion(amount, baseCurrency, BigDecimal.ONE, false));
    }

    public CurrencyRatesResponse ratesSnapshot() {
        Map<String, BigDecimal> all = currentRates();
        Map<String, BigDecimal> filtered = new LinkedHashMap<>();
        for (String code : supportedCurrencies) {
            if (code.equals(baseCurrency)) {
                filtered.put(code, BigDecimal.ONE);
            } else if (all.containsKey(code)) {
                filtered.put(code, all.get(code));
            }
        }

        CachedRates snapshot = cache;
        return new CurrencyRatesResponse(
                baseCurrency,
                filtered,
                snapshot != null,
                snapshot != null ? snapshot.fetchedAt() : null,
                provider.sourceName());
    }

    private Map<String, BigDecimal> currentRates() {
        CachedRates snapshot = cache;
        if (snapshot != null && snapshot.fetchedAt().plus(cacheTtl).isAfter(Instant.now())) {
            return snapshot.rates();
        }

        synchronized (this) {
            snapshot = cache;
            if (snapshot != null && snapshot.fetchedAt().plus(cacheTtl).isAfter(Instant.now())) {
                return snapshot.rates();
            }

            Optional<Map<String, BigDecimal>> fetched = provider.fetchLatestRates(baseCurrency);
            if (fetched.isPresent() && !fetched.get().isEmpty()) {
                cache = new CachedRates(Map.copyOf(fetched.get()), Instant.now());
                return cache.rates();
            }

            return snapshot != null ? snapshot.rates() : Map.of();
        }
    }
}
