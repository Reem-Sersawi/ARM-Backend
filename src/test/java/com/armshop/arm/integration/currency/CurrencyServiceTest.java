package com.armshop.arm.integration.currency;

import com.armshop.arm.support.FixedRatesProvider;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CurrencyServiceTest {

    @Test
    void convertsUsingRetrievedRatesAndCachesThem() {
        FixedRatesProvider provider = new FixedRatesProvider(Map.of(
                "ILS", new BigDecimal("3.70"),
                "JOD", new BigDecimal("0.709")));
        CurrencyService service = new CurrencyService(provider, "USD", "USD,ILS,JOD", 60);

        Conversion ils = service.convert(new BigDecimal("10.00"), "ils");
        Conversion jod = service.convert(new BigDecimal("10.00"), "JOD");

        assertTrue(ils.converted());
        assertEquals("ILS", ils.currency());
        assertEquals(new BigDecimal("37.00"), ils.amount());
        assertEquals(new BigDecimal("7.09"), jod.amount());
        assertEquals(1, provider.getCalls());
    }

    @Test
    void keepsBaseCurrencyWhenServiceIsUnavailable() {
        CurrencyService service = new CurrencyService(
                FixedRatesProvider.unavailable(), "USD", "USD,ILS", 60);

        Conversion result = service.convert(new BigDecimal("10.00"), "ILS");

        assertFalse(result.converted());
        assertEquals("USD", result.currency());
        assertEquals(new BigDecimal("10.00"), result.amount());
        assertFalse(service.ratesSnapshot().live());
    }

    @Test
    void unsupportedCurrencyIsNotConverted() {
        CurrencyService service = new CurrencyService(
                new FixedRatesProvider(Map.of("GBP", new BigDecimal("0.8"))), "USD", "USD,ILS", 60);

        assertFalse(service.isSupported("GBP"));
        assertFalse(service.convert(BigDecimal.TEN, "GBP").converted());
    }
}
