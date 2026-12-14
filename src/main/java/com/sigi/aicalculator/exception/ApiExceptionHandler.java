package com.sigi.aicalculator.exception;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.sigi.aicalculator.controller.dto.ApiErrorResponse;
import com.sigi.aicalculator.logging.RequestLoggingFilter;
import com.sigi.aicalculator.logging.LogPayloadFormatter;
import org.slf4j.MDC;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private final LogPayloadFormatter logFormatter;

    public ApiExceptionHandler(LogPayloadFormatter logFormatter) {
        this.logFormatter = logFormatter;
    }

    @ExceptionHandler(CalculatorException.class)
    public ResponseEntity<ApiErrorResponse> handleCalculatorException(CalculatorException exception) {
        return ResponseEntity.badRequest().body(
                ApiErrorResponse.from(MDC.get(RequestLoggingFilter.TRACE_ID_KEY), exception.code(), exception.getMessage(), exception.errors()));
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException exception,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Throwable cause = exception.getMostSpecificCause();
        if (LOGGER.isDebugEnabled()) {
            LOGGER.debug("request_diagnostic detail={}", logFormatter.diagnostic(cause));
        }
        ValidationError error = jsonRequestError(cause);
        String code = error.code().equals("MALFORMED_JSON") ? "MALFORMED_JSON" : "INVALID_REQUEST";
        String message = error.code().equals("UNKNOWN_FIELD")
                ? "The request contains an unsupported field." : error.message();
        ApiErrorResponse body = ApiErrorResponse.from(MDC.get(RequestLoggingFilter.TRACE_ID_KEY), code, message, List.of(error));
        return new ResponseEntity<>(body, headers, status);
    }

    private ValidationError jsonRequestError(Throwable cause) {
        Map<String, Object> details = new LinkedHashMap<>();
        if (cause instanceof UnrecognizedPropertyException unknown) {
            List<String> allowedFields = unknown.getKnownPropertyIds().stream().map(Object::toString).sorted().toList();
            details.put("allowedFields", allowedFields);
            return new ValidationError(unknown.getPropertyName(), "UNKNOWN_FIELD",
                    "'" + unknown.getPropertyName() + "' is not supported. Allowed fields: "
                            + String.join(", ", allowedFields) + ".", null, details);
        }
        if (cause instanceof MismatchedInputException mismatch && mismatch.getTargetType() == String.class) {
            String field = mismatch.getPath().stream().map(JsonMappingException.Reference::getFieldName)
                    .filter(java.util.Objects::nonNull).reduce((first, last) -> last).orElse("body");
            details.put("expectedType", "string");
            String example = field.equals("operation") ? "+" : "12.50";
            return new ValidationError(field, "INVALID_FIELD_TYPE",
                    "Provide this field as a JSON string, for example \"" + example + "\".", null, details);
        }
        details.putAll(jsonLocation(cause));
        return new ValidationError("body", "MALFORMED_JSON",
                "Send one valid JSON object. Use unique field names and do not append another JSON value.", null, details);
    }

    private Map<String, Object> jsonLocation(Throwable cause) {
        Map<String, Object> details = new LinkedHashMap<>();
        if (cause instanceof JsonProcessingException jsonException) {
            if (jsonException.getLocation() != null) {
                details.put("line", jsonException.getLocation().getLineNr());
                details.put("column", jsonException.getLocation().getColumnNr());
            }
        }
        return details;
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception exception, Object body,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (status.is5xxServerError()) {
            return serverError(exception, headers, status);
        }
        HttpStatus httpStatus = HttpStatus.valueOf(status.value());
        String message = body instanceof ProblemDetail problem && problem.getDetail() != null
                ? problem.getDetail() : httpStatus.getReasonPhrase();
        Map<String, Object> details = new LinkedHashMap<>();
        if (!headers.getAllow().isEmpty()) {
            details.put("allowedMethods", headers.getAllow().stream().map(Object::toString).sorted().toList());
        }
        if (!headers.getAccept().isEmpty()) {
            details.put("supportedContentTypes", headers.getAccept().stream().map(Object::toString).toList());
        }
        return new ResponseEntity<>(ApiErrorResponse.from(MDC.get(RequestLoggingFilter.TRACE_ID_KEY), httpStatus.name(), message,
                List.of(new ValidationError("request", httpStatus.name(), message, null, details))), headers, status);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpectedException(Exception exception) {
        return serverError(exception, new HttpHeaders(), HttpStatus.INTERNAL_SERVER_ERROR);
    }

    private ResponseEntity<Object> serverError(Exception exception, HttpHeaders headers, HttpStatusCode status) {
        LOGGER.error("Unexpected request failure", exception);
        return new ResponseEntity<>(ApiErrorResponse.from(MDC.get(RequestLoggingFilter.TRACE_ID_KEY), "INTERNAL_SERVER_ERROR",
                "The server could not complete the request. Retry or contact the application owner.", List.of()),
                headers, status);
    }
}
