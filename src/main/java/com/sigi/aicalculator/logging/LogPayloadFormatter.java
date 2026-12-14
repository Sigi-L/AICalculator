package com.sigi.aicalculator.logging;

import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sigi.aicalculator.controller.dto.ApiErrorDetail;
import com.sigi.aicalculator.controller.dto.ApiErrorResponse;
import com.sigi.aicalculator.controller.dto.CalculationRequest;
import com.sigi.aicalculator.controller.dto.CalculationResponse;
import com.sigi.aicalculator.controller.dto.ConfigResponse;
import com.sigi.aicalculator.model.ApplicationLogLevel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class LogPayloadFormatter {

    private static final Logger LOGGER = LoggerFactory.getLogger(LogPayloadFormatter.class);
    private final ObjectMapper objectMapper;
    private final int maxPayloadLength;

    public LogPayloadFormatter(ObjectMapper objectMapper, int maxPayloadLength) {
        if (maxPayloadLength < 64) {
            throw new IllegalArgumentException("Log payload length must be at least 64 characters");
        }
        this.objectMapper = java.util.Objects.requireNonNull(objectMapper);
        this.maxPayloadLength = maxPayloadLength;
    }

    public String input(Object body) {
        Map<String, Object> fields = new LinkedHashMap<>();
        if (body instanceof CalculationRequest calculation) {
            fields.put("left", bounded(calculation.left()));
            fields.put("operation", bounded(calculation.operation()));
            fields.put("right", bounded(calculation.right()));
        } else if (body instanceof Map<?, ?> updates) {
            for (var entry : updates.entrySet()) {
                if (fields.size() >= maxPayloadLength) {
                    fields.put("[truncated]", "additional fields omitted");
                    break;
                }
                String name = String.valueOf(entry.getKey());
                Object value = entry.getValue();
                boolean supported = List.of("MAX_INTEGER_DIGITS", "MAX_FRACTION_DIGITS", "DIVISION_SCALE", "LOG_LEVEL").contains(name);
                Object preview = !supported ? "[redacted]" : name.equals("LOG_LEVEL")
                        ? (value instanceof String text && ApplicationLogLevel.supportedValues().contains(text)
                                ? text : "[invalid log level]")
                        : numericConfigValue(value);
                fields.put(bounded(name), preview);
            }
        } else {
            return "[input not available]";
        }
        return encode(fields);
    }

    public String output(Object body) {
        if (body instanceof ApiErrorResponse error) {
            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("traceId", error.traceId());
            summary.put("code", error.code());
            summary.put("message", bounded(error.message()));
            summary.put("errors", error.errors().stream().limit(maxPayloadLength).map(this::errorSummary).toList());
            return encode(summary);
        }
        if (body instanceof CalculationResponse calculation) {
            return encode(Map.of("result", bounded(calculation.result())));
        }
        if (body instanceof ConfigResponse) {
            return encode(body);
        }
        return "[response not available]";
    }

    public String text(String value) {
        return encode(bounded(value));
    }

    public String diagnostic(Throwable cause) {
        Map<String, Object> diagnostic = new LinkedHashMap<>();
        diagnostic.put("exception", cause.getClass().getName());
        if (cause instanceof UnrecognizedPropertyException unknown) {
            diagnostic.put("field", bounded(unknown.getPropertyName()));
            diagnostic.put("targetType", unknown.getReferringClass().getName());
            diagnostic.put("reason", "Unrecognized field for the request target type");
        } else if (cause instanceof MismatchedInputException mismatch) {
            diagnostic.put("targetType", mismatch.getTargetType() == null ? "unknown" : mismatch.getTargetType().getName());
            diagnostic.put("reason", "JSON value could not be bound to the request target type");
        } else {
            diagnostic.put("reason", "JSON syntax or binding failure; raw source omitted");
        }
        if (cause instanceof JsonProcessingException json && json.getLocation() != null) {
            diagnostic.put("line", json.getLocation().getLineNr());
            diagnostic.put("column", json.getLocation().getColumnNr());
        }
        return encode(diagnostic);
    }

    private Object numericConfigValue(Object value) {
        if (value == null || value instanceof Byte || value instanceof Short || value instanceof Integer
                || value instanceof Long) {
            return value;
        }
        if (value instanceof BigInteger number) {
            return bounded(number.toString());
        }
        return "[invalid non-integer value]";
    }

    private Map<String, Object> errorSummary(ApiErrorDetail error) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("field", bounded(error.field()));
        summary.put("code", error.code());
        summary.put("message", bounded(error.message()));
        if (error.rejectedValue() != null) {
            summary.put("rejectedValue", (error.code().equals("INVALID_CONFIG_TYPE") || error.code().equals("INVALID_LOG_LEVEL"))
                    ? "[redacted invalid value]" : bounded(error.rejectedValue()));
        }
        error.attributes().forEach((name, value) -> {
            if (!name.equals("reason")) {
                summary.put(name, value);
            }
        });
        return summary;
    }

    private String encode(Object value) {
        try {
            String encoded = objectMapper.writeValueAsString(value)
                    .replace("\u0085", "\\u0085").replace("\u2028", "\\u2028").replace("\u2029", "\\u2029");
            return bounded(encoded);
        } catch (JsonProcessingException exception) {
            LOGGER.warn("Could not serialize log preview; omitting the payload", exception);
            return "[log preview unavailable]";
        }
    }

    private String bounded(String value) {
        if (value == null || value.length() <= maxPayloadLength) {
            return value;
        }
        String marker = " [truncated]";
        int end = maxPayloadLength - marker.length();
        if (Character.isHighSurrogate(value.charAt(end - 1))) {
            end--;
        }
        return value.substring(0, end) + marker;
    }
}
