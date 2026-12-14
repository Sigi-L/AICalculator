package com.sigi.aicalculator.service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import com.sigi.aicalculator.model.CalculatorSettings;
import com.sigi.aicalculator.validation.SettingsValidator;

public final class CalculatorConfigService {

    private final SettingsValidator validator;
    private volatile CalculatorSettings currentSettings;

    public CalculatorConfigService(CalculatorSettings initialSettings, SettingsValidator validator) {
        this.validator = Objects.requireNonNull(validator);
        Objects.requireNonNull(initialSettings, "Initial settings must be supplied");
        this.currentSettings = validator.mergeAndValidate(initialSettings, Map.of(
                "MAX_INTEGER_DIGITS", initialSettings.maxIntegerDigits(),
                "MAX_FRACTION_DIGITS", initialSettings.maxFractionDigits(),
                "DIVISION_SCALE", initialSettings.divisionScale()));
    }

    public CalculatorSettings getSettings() {
        return currentSettings;
    }

    public synchronized CalculatorSettings updateSettings(Map<String, ?> updates) {
        Map<String, ?> suppliedFields = updates == null ? null : new LinkedHashMap<>(updates);
        CalculatorSettings candidate = validator.mergeAndValidate(currentSettings, suppliedFields);
        currentSettings = candidate;
        return candidate;
    }
}
