package com.sigi.aicalculator.exception;

import java.util.List;

public final class CalculatorException extends RuntimeException {

    private final String code;
    private final List<ValidationError> errors;

    public CalculatorException(String code, String message, List<ValidationError> errors) {
        super(message);
        this.code = code;
        this.errors = List.copyOf(errors);
    }

    public String code() {
        return code;
    }

    public List<ValidationError> errors() {
        return errors;
    }
}
