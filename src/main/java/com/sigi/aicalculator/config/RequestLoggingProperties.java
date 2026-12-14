package com.sigi.aicalculator.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "request-logging", ignoreUnknownFields = false)
public record RequestLoggingProperties(@NotNull @Min(64) @Max(16384) Integer maxPayloadLength) {
}
