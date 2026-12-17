package com.armshop.arm.controller;

import com.armshop.arm.dto.ConversionResponse;
import com.armshop.arm.dto.CurrencyRatesResponse;
import com.armshop.arm.exception.BadRequestException;
import com.armshop.arm.integration.currency.Conversion;
import com.armshop.arm.integration.currency.CurrencyService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/currency")
public class CurrencyController {

    private final CurrencyService currencyService;

    public CurrencyController(CurrencyService currencyService) {
        this.currencyService = currencyService;
    }

    @GetMapping("/rates")
    public CurrencyRatesResponse rates() {
        return currencyService.ratesSnapshot();
    }

    @GetMapping("/convert")
    public ConversionResponse convert(
            @RequestParam BigDecimal amount,
            @RequestParam String to) {

        if (amount.signum() < 0) {
            throw new BadRequestException("Amount cannot be negative");
        }
        if (!currencyService.isSupported(to)) {
            throw new BadRequestException("Unsupported currency. Allowed: "
                    + String.join(", ", currencyService.supportedCurrencies()));
        }

        Conversion conversion = currencyService.convert(amount, to);
        return new ConversionResponse(
                amount,
                currencyService.baseCurrency(),
                conversion.amount(),
                conversion.currency(),
                conversion.rate(),
                conversion.converted());
    }
}
