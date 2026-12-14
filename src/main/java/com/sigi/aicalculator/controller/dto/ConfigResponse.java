package com.sigi.aicalculator.controller.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.sigi.aicalculator.model.CalculatorSettings;
import com.sigi.aicalculator.model.CalculationRequirements;
import com.sigi.aicalculator.model.RuntimeConfiguration;
import com.sigi.aicalculator.model.ApplicationLogLevel;

public record ConfigResponse(
        @JsonProperty("MAX_INTEGER_DIGITS") int maxIntegerDigits,
        @JsonProperty("MAX_FRACTION_DIGITS") int maxFractionDigits,
        @JsonProperty("DIVISION_SCALE") int divisionScale,
        @JsonProperty("LOG_LEVEL") ApplicationLogLevel logLevel, CalculationRequirements requirements) {

    public static ConfigResponse from(RuntimeConfiguration configuration, CalculationRequirements requirements) {
        CalculatorSettings settings = configuration.calculatorSettings();
        return new ConfigResponse(settings.maxIntegerDigits(), settings.maxFractionDigits(), settings.divisionScale(), configuration.logLevel(), requirements);
    }
}
