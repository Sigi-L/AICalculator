package com.sigi.aicalculator.controller.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.sigi.aicalculator.model.CalculatorSettings;
import com.sigi.aicalculator.model.CalculationRequirements;

public record ConfigResponse(
        @JsonProperty("MAX_INTEGER_DIGITS") int maxIntegerDigits,
        @JsonProperty("MAX_FRACTION_DIGITS") int maxFractionDigits,
        @JsonProperty("DIVISION_SCALE") int divisionScale, CalculationRequirements requirements) {

    public static ConfigResponse from(CalculatorSettings settings, CalculationRequirements requirements) {
        return new ConfigResponse(settings.maxIntegerDigits(), settings.maxFractionDigits(), settings.divisionScale(), requirements);
    }
}
