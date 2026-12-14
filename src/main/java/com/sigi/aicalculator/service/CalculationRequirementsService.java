package com.sigi.aicalculator.service;

import java.util.List;
import java.util.Objects;

import com.sigi.aicalculator.model.CalculationRequirements;
import com.sigi.aicalculator.model.CalculatorSettings;
import com.sigi.aicalculator.model.Operation;

public final class CalculationRequirementsService {

    private final int maxOperandLength;

    public CalculationRequirementsService(int maxOperandLength) {
        if (maxOperandLength < 1) {
            throw new IllegalArgumentException("Maximum operand length must be positive");
        }
        this.maxOperandLength = maxOperandLength;
    }

    public CalculationRequirements describe(CalculatorSettings settings) {
        Objects.requireNonNull(settings, "Calculator settings must be supplied");
        String maximum = maximumMagnitude(settings, maxOperandLength);
        String minimum = maxOperandLength == 1 ? "0" : "-" + maximumMagnitude(settings, maxOperandLength - 1);
        return new CalculationRequirements(List.of("left", "operation", "right"), "string",
                Operation.supportedSymbols(), minimum, maximum, settings.maxIntegerDigits(),
                settings.maxFractionDigits(), maxOperandLength, true);
    }

    private String maximumMagnitude(CalculatorSettings settings, int availableCharacters) {
        int integerDigits = Math.min(settings.maxIntegerDigits(), availableCharacters);
        int fractionDigits = Math.min(settings.maxFractionDigits(), Math.max(0, availableCharacters - integerDigits - 1));
        String integerPart = "9".repeat(integerDigits);
        return fractionDigits == 0 ? integerPart : integerPart + "." + "9".repeat(fractionDigits);
    }
}
