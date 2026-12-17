package com.armshop.arm.integration.currency;

import com.armshop.arm.exception.BadRequestException;
import com.armshop.arm.model.User;
import com.armshop.arm.security.CurrentUserService;

import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class DisplayCurrencyResolver {

    private final CurrencyService currencyService;
    private final CurrentUserService currentUserService;

    public DisplayCurrencyResolver(
            CurrencyService currencyService,
            CurrentUserService currentUserService) {
        this.currencyService = currencyService;
        this.currentUserService = currentUserService;
    }

    public String resolve(String requestedCurrency) {
        if (requestedCurrency != null && !requestedCurrency.isBlank()) {
            if (!currencyService.isSupported(requestedCurrency)) {
                throw new BadRequestException("Unsupported currency. Allowed: "
                        + String.join(", ", currencyService.supportedCurrencies()));
            }
            return requestedCurrency.trim().toUpperCase();
        }

        return currentUserService.currentUser()
                .map(User::getPreferredCurrency)
                .filter(Objects::nonNull)
                .filter(currencyService::isSupported)
                .map(String::toUpperCase)
                .orElse(currencyService.baseCurrency());
    }
}
