package com.sigi.aicalculator.model;

import java.util.Objects;

public record RuntimeConfiguration(CalculatorSettings calculatorSettings, ApplicationLogLevel logLevel) {

    public RuntimeConfiguration {
        Objects.requireNonNull(calculatorSettings, "Calculator settings must be supplied");
        Objects.requireNonNull(logLevel, "Log level must be supplied");
    }
}
