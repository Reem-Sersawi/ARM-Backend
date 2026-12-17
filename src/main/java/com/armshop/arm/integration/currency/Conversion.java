package com.armshop.arm.integration.currency;

import java.math.BigDecimal;

public record Conversion(BigDecimal amount, String currency, BigDecimal rate, boolean converted) {
}
