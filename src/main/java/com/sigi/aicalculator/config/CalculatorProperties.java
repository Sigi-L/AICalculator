package com.sigi.aicalculator.config;

import com.sigi.aicalculator.model.ApplicationLogLevel;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "calculator", ignoreUnknownFields = false)
public record CalculatorProperties(
        @NotNull @Min(1) @Max(1000) Integer maxIntegerDigits,
        @NotNull @Min(0) @Max(100) Integer maxFractionDigits,
        @NotNull @Min(0) @Max(100) Integer divisionScale,
        @NotNull ApplicationLogLevel logLevel) {
}
