package com.sigi.aicalculator.validation;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.sigi.aicalculator.exception.CalculatorException;
import com.sigi.aicalculator.exception.ValidationError;
import com.sigi.aicalculator.model.CalculatorSettings;

public final class SettingsValidator {

    public List<String> supportedFields() {
        return List.of("MAX_INTEGER_DIGITS", "MAX_FRACTION_DIGITS", "DIVISION_SCALE");
    }

    public CalculatorSettings mergeAndValidate(CalculatorSettings current, Map<String, ?> updates) {
        Objects.requireNonNull(current, "Current settings must be supplied");
        if (updates == null || updates.isEmpty()) {
            throw invalid(List.of(new ValidationError("body", "EMPTY_CONFIG_UPDATE",
                    "Provide at least one configuration field with an integer value.", null,
                    Map.of("allowedValues", supportedFields()))));
        }
        List<ValidationError> errors = new ArrayList<>();
        for (String field : updates.keySet()) {
            if (!supportedFields().contains(field)) {
                errors.add(new ValidationError(field, "UNKNOWN_SETTING",
                        "Use one of the supported configuration field names exactly as listed.", null,
                        Map.of("allowedValues", supportedFields())));
            }
        }
        int integerDigits = readValue(updates, "MAX_INTEGER_DIGITS", current.maxIntegerDigits(), 1, 1000, errors);
        int fractionDigits = readValue(updates, "MAX_FRACTION_DIGITS", current.maxFractionDigits(), 0, 100, errors);
        int divisionScale = readValue(updates, "DIVISION_SCALE", current.divisionScale(), 0, 100, errors);
        if (!errors.isEmpty()) {
            throw invalid(errors);
        }
        return new CalculatorSettings(integerDigits, fractionDigits, divisionScale);
    }

    private int readValue(Map<String, ?> updates, String field, int currentValue,
                          int minimum, int maximum, List<ValidationError> errors) {
        if (!updates.containsKey(field)) {
            return currentValue;
        }
        Object value = updates.get(field);
        if (value == null) {
            errors.add(new ValidationError(field, "CONFIG_VALUE_REQUIRED",
                    "Provide an integer value, or omit this field to leave it unchanged.", null, Map.of()));
            return currentValue;
        }
        if (!(value instanceof Byte || value instanceof Short || value instanceof Integer
                || value instanceof Long || value instanceof BigInteger)) {
            errors.add(new ValidationError(field, "INVALID_CONFIG_TYPE",
                    "Provide a JSON integer, without quotes, decimal places, or exponent notation.",
                    value.toString(), Map.of("expectedType", "integer")));
            return currentValue;
        }
        BigInteger number = new BigInteger(value.toString());
        if (number.compareTo(BigInteger.valueOf(minimum)) < 0
                || number.compareTo(BigInteger.valueOf(maximum)) > 0) {
            errors.add(new ValidationError(field, "CONFIG_OUT_OF_RANGE",
                    "Provide an integer between " + minimum + " and " + maximum + ", inclusive.",
                    value.toString(), Map.of("actual", number, "minimum", minimum, "maximum", maximum)));
            return currentValue;
        }
        return number.intValueExact();
    }

    private CalculatorException invalid(List<ValidationError> errors) {
        return new CalculatorException("VALIDATION_FAILED",
                "Configuration was not changed. Correct the listed fields and retry.", errors);
    }
}
