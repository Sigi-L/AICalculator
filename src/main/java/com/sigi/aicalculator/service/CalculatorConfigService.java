package com.sigi.aicalculator.service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import com.sigi.aicalculator.model.ApplicationLogLevel;
import com.sigi.aicalculator.model.RuntimeConfiguration;
import com.sigi.aicalculator.validation.SettingsValidator;

public final class CalculatorConfigService {

    private final SettingsValidator validator;
    private final ApplicationLogLevelController logLevels;
    private RuntimeConfiguration currentConfiguration;

    public CalculatorConfigService(RuntimeConfiguration initialConfiguration, SettingsValidator validator,
                                   ApplicationLogLevelController logLevels) {
        this.validator = Objects.requireNonNull(validator);
        this.logLevels = Objects.requireNonNull(logLevels);
        Objects.requireNonNull(initialConfiguration, "Initial configuration must be supplied");
        var settings = initialConfiguration.calculatorSettings();
        this.currentConfiguration = validator.mergeAndValidate(initialConfiguration, Map.of(
                "MAX_INTEGER_DIGITS", settings.maxIntegerDigits(),
                "MAX_FRACTION_DIGITS", settings.maxFractionDigits(),
                "DIVISION_SCALE", settings.divisionScale(),
                "LOG_LEVEL", initialConfiguration.logLevel().name()));
        logLevels.apply(currentConfiguration.logLevel());
    }

    public synchronized RuntimeConfiguration getConfiguration() {
        return currentConfiguration;
    }

    public synchronized RuntimeConfiguration updateConfiguration(Map<String, ?> updates) {
        Map<String, ?> suppliedFields = updates == null ? null : new LinkedHashMap<>(updates);
        RuntimeConfiguration candidate = validator.mergeAndValidate(currentConfiguration, suppliedFields);
        if (candidate.logLevel() != currentConfiguration.logLevel()) {
            applyLogLevel(candidate.logLevel());
        }
        currentConfiguration = candidate;
        return candidate;
    }

    private void applyLogLevel(ApplicationLogLevel level) {
        try {
            logLevels.apply(level);
        } catch (RuntimeException failure) {
            try {
                logLevels.apply(currentConfiguration.logLevel());
            } catch (RuntimeException recoveryFailure) {
                failure.addSuppressed(recoveryFailure);
                throw new IllegalStateException("Log level update and restoration failed; configuration was not published", failure);
            }
            throw new IllegalStateException("Log level update failed; previous configuration was restored", failure);
        }
    }
}
