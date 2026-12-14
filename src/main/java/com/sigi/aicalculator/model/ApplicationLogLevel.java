package com.sigi.aicalculator.model;

import java.util.Arrays;
import java.util.List;

public enum ApplicationLogLevel {
    DEBUG, INFO, WARN, ERROR;

    public static List<String> supportedValues() {
        return Arrays.stream(values()).map(Enum::name).toList();
    }
}
