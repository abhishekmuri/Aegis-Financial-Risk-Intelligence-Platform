package com.aegis.platform.common.domain;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public final class AegisValueObjects {

    private AegisValueObjects() {
    }

    public record Money(@NotNull BigDecimal amount, @NotBlank String currency) {
    }

    public record GeoLocation(String country, String region, String city) {
    }

    public record DeviceFingerprint(String deviceId, String ipAddress, String channel) {
    }
}
