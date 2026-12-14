package com.sigi.aicalculator.model;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public enum Operation {
    ADD("+"),
    SUBTRACT("-"),
    MULTIPLY("*"),
    DIVIDE("/");

    private final String symbol;

    Operation(String symbol) {
        this.symbol = symbol;
    }

    public static Optional<Operation> fromSymbol(String symbol) {
        return Arrays.stream(values()).filter(operation -> operation.symbol.equals(symbol)).findFirst();
    }

    public static List<String> supportedSymbols() {
        return Arrays.stream(values()).map(operation -> operation.symbol).toList();
    }
}
