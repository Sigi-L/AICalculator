package com.sigi.aicalculator.exception;

import java.util.Map;

public record ValidationError(
        String field, String code, String message, String rejectedValue, Map<String, Object> details) {

    public ValidationError {
        details = Map.copyOf(details);
    }
}
