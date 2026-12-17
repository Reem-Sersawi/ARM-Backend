package com.armshop.arm.integration.currency;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Component
public class OpenErApiExchangeRateProvider implements ExchangeRateProvider {

    private static final Logger log = LoggerFactory.getLogger(OpenErApiExchangeRateProvider.class);

    private final RestClient restClient;
    private final boolean enabled;

    public OpenErApiExchangeRateProvider(
            @Value("${app.currency.provider-url:https://open.er-api.com}") String baseUrl,
            @Value("${app.currency.rates-enabled:true}") boolean enabled) {

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(3));
        requestFactory.setReadTimeout(Duration.ofSeconds(5));

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
        this.enabled = enabled;
    }

    @Override
    public Optional<Map<String, BigDecimal>> fetchLatestRates(String baseCurrency) {
        if (!enabled) {
            return Optional.empty();
        }

        try {
            Map<?, ?> body = restClient.get()
                    .uri("/v6/latest/{base}", baseCurrency)
                    .retrieve()
                    .body(Map.class);

            if (body == null || !"success".equals(String.valueOf(body.get("result")))) {
                log.warn("Exchange rate service returned an unsuccessful response");
                return Optional.empty();
            }

            if (!(body.get("rates") instanceof Map<?, ?> rawRates)) {
                return Optional.empty();
            }

            Map<String, BigDecimal> rates = new HashMap<>();
            rawRates.forEach((code, value) -> {
                if (code != null && value instanceof Number) {
                    rates.put(code.toString().toUpperCase(), new BigDecimal(value.toString()));
                }
            });

            log.info("Fetched {} exchange rates for base {}", rates.size(), baseCurrency);
            return Optional.of(rates);

        } catch (RestClientException | IllegalArgumentException ex) {
            log.warn("Could not fetch exchange rates: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public String sourceName() {
        return "ExchangeRate-API (open.er-api.com)";
    }
}
