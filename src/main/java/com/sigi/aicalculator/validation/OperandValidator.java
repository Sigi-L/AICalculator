package com.sigi.aicalculator.validation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

import com.sigi.aicalculator.exception.ValidationError;
import com.sigi.aicalculator.model.CalculatorSettings;

public final class OperandValidator {

    private static final Pattern DECIMAL_FORMAT = Pattern.compile("-?[0-9]+(?:\\.[0-9]+)?");

    private final int maxOperandLength;

    public OperandValidator(int maxOperandLength) {
        if (maxOperandLength < 1) {
            throw new IllegalArgumentException("Maximum operand length must be positive");
        }
        this.maxOperandLength = maxOperandLength;
    }

    public List<ValidationError> validate(String field, String operand, CalculatorSettings settings) {
        Objects.requireNonNull(settings, "Calculator settings must be supplied");
        if (operand == null || operand.isEmpty()) {
            return List.of(new ValidationError(field, "OPERAND_REQUIRED",
                    "Provide a non-empty decimal string, for example 12.50 or -2.", operand, Map.of()));
        }
        if (operand.length() > maxOperandLength) {
            return List.of(new ValidationError(field, "OPERAND_TOO_LONG",
                    "Use no more than " + maxOperandLength + " characters, including the sign and decimal point.",
                    null, Map.of("actual", operand.length(), "maximum", maxOperandLength)));
        }
        if (!DECIMAL_FORMAT.matcher(operand).matches()) {
            return List.of(new ValidationError(field, "INVALID_NUMBER_FORMAT",
                    "Use digits with an optional leading minus and decimal point, for example 12.50 or -2. "
                            + "Do not use spaces, a leading plus, scientific notation, or commas.", operand, Map.of()));
        }
        return validateDigitCounts(field, operand, settings);
    }

    private List<ValidationError> validateDigitCounts(String field, String operand, CalculatorSettings settings) {
        List<ValidationError> errors = new ArrayList<>();
        int decimalPoint = operand.indexOf('.');
        int integerEnd = decimalPoint < 0 ? operand.length() : decimalPoint;
        int integerStart = operand.charAt(0) == '-' ? 1 : 0;
        while (integerStart < integerEnd - 1 && operand.charAt(integerStart) == '0') {
            integerStart++;
        }
        int integerDigits = integerEnd - integerStart;
        int fractionDigits = decimalPoint < 0 ? 0 : operand.length() - decimalPoint - 1;
        if (integerDigits > settings.maxIntegerDigits()) {
            errors.add(new ValidationError(field, "MAX_INTEGER_DIGITS_EXCEEDED",
                    "Use no more than " + settings.maxIntegerDigits() + " integer digits, ignoring leading zeros.",
                    operand, Map.of("actual", integerDigits, "maximum", settings.maxIntegerDigits())));
        }
        if (fractionDigits > settings.maxFractionDigits()) {
            errors.add(new ValidationError(field, "MAX_FRACTION_DIGITS_EXCEEDED",
                    "Use no more than " + settings.maxFractionDigits()
                            + " digits after the decimal point, including trailing zeros.",
                    operand, Map.of("actual", fractionDigits, "maximum", settings.maxFractionDigits())));
        }
        return List.copyOf(errors);
    }
}
