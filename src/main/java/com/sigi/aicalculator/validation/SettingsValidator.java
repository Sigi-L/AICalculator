package com.sigi.aicalculator.validation;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.sigi.aicalculator.exception.CalculatorException;
import com.sigi.aicalculator.exception.ValidationError;
import com.sigi.aicalculator.model.CalculatorSettings;
import com.sigi.aicalculator.model.ApplicationLogLevel;
import com.sigi.aicalculator.model.RuntimeConfiguration;

public final class SettingsValidator {

    public List<String> supportedFields() {
        return List.of("MAX_INTEGER_DIGITS", "MAX_FRACTION_DIGITS", "DIVISION_SCALE", "LOG_LEVEL");
    }

    public RuntimeConfiguration mergeAndValidate(RuntimeConfiguration current, Map<String, ?> updates) {
        Objects.requireNonNull(current, "Current settings must be supplied");
        if (updates == null || updates.isEmpty()) {
            throw invalid(List.of(new ValidationError("body", "EMPTY_CONFIG_UPDATE",
                    "Provide at least one configuration field with a supported value.", null,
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
        CalculatorSettings settings = current.calculatorSettings();
        int integerDigits = readValue(updates, "MAX_INTEGER_DIGITS", settings.maxIntegerDigits(), 1, 1000, errors);
        int fractionDigits = readValue(updates, "MAX_FRACTION_DIGITS", settings.maxFractionDigits(), 0, 100, errors);
        int divisionScale = readValue(updates, "DIVISION_SCALE", settings.divisionScale(), 0, 100, errors);
        ApplicationLogLevel level = readLogLevel(updates, current.logLevel(), errors);
        if (!errors.isEmpty()) {
            throw invalid(errors);
        }
        return new RuntimeConfiguration(new CalculatorSettings(integerDigits, fractionDigits, divisionScale), level);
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

    private ApplicationLogLevel readLogLevel(Map<String, ?> updates, ApplicationLogLevel current,
                                            List<ValidationError> errors) {
        if (!updates.containsKey("LOG_LEVEL")) {
            return current;
        }
        Object value = updates.get("LOG_LEVEL");
        if (value == null) {
            errors.add(new ValidationError("LOG_LEVEL", "CONFIG_VALUE_REQUIRED",
                    "Provide a log level, or omit this field to leave it unchanged.", null,
                    Map.of("allowedValues", ApplicationLogLevel.supportedValues())));
        } else if (!(value instanceof String text)) {
            errors.add(new ValidationError("LOG_LEVEL", "INVALID_CONFIG_TYPE",
                    "Provide a JSON string: DEBUG, INFO, WARN, or ERROR.", value.toString(),
                    Map.of("expectedType", "string", "allowedValues", ApplicationLogLevel.supportedValues())));
        } else {
            try {
                return ApplicationLogLevel.valueOf(text);
            } catch (IllegalArgumentException invalidLevel) {
                errors.add(new ValidationError("LOG_LEVEL", "INVALID_LOG_LEVEL",
                        "Choose DEBUG, INFO, WARN, or ERROR exactly as shown.", text,
                        Map.of("allowedValues", ApplicationLogLevel.supportedValues())));
            }
        }
        return current;
    }

    private CalculatorException invalid(List<ValidationError> errors) {
        return new CalculatorException("VALIDATION_FAILED",
                "Configuration was not changed. Correct the listed fields and retry.", errors);
    }
}
