package com.sigi.aicalculator.model;

import java.util.List;

public record CalculationRequirements(
        List<String> requiredFields, String fieldType, List<String> validOperators,
        String minimumOperand, String maximumOperand, int maximumIntegerDigits,
        int maximumFractionDigits, int maximumOperandLength, boolean leadingZerosAllowed) {

    public CalculationRequirements {
        requiredFields = List.copyOf(requiredFields);
        validOperators = List.copyOf(validOperators);
    }
}
