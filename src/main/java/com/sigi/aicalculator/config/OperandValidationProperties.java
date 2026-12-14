package com.sigi.aicalculator.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "calculator-input", ignoreUnknownFields = false)
public record OperandValidationProperties(@NotNull @Min(1) @Max(1200) Integer maxOperandLength) {
}
