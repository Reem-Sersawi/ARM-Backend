package com.armshop.arm.service.pricing;

import com.armshop.arm.exception.BadRequestException;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.stream.Collectors;

public enum ShippingZone {

    GAZA(new BigDecimal("3.00")),
    NORTH_GAZA(new BigDecimal("4.00")),
    DEIR_AL_BALAH(new BigDecimal("4.00")),
    KHAN_YUNIS(new BigDecimal("5.00")),
    RAFAH(new BigDecimal("5.00"));

    private final BigDecimal fee;

    ShippingZone(BigDecimal fee) {
        this.fee = fee;
    }

    public BigDecimal getFee() {
        return fee;
    }

    public static ShippingZone fromValue(String value) {
        String normalized = value.trim().toUpperCase().replace(' ', '_').replace('-', '_');
        try {
            return ShippingZone.valueOf(normalized);
        } catch (IllegalArgumentException ex) {
            String allowed = Arrays.stream(values())
                    .map(Enum::name)
                    .collect(Collectors.joining(", "));
            throw new BadRequestException("Unknown shipping zone. Allowed: " + allowed);
        }
    }
}
