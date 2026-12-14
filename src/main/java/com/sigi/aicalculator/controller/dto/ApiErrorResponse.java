package com.sigi.aicalculator.controller.dto;

import java.util.List;

import com.sigi.aicalculator.exception.ValidationError;

public record ApiErrorResponse(String traceId, String code, String message, List<ApiErrorDetail> errors) {

    public ApiErrorResponse {
        errors = List.copyOf(errors);
    }

    public static ApiErrorResponse from(String traceId, String code, String message, List<ValidationError> errors) {
        return new ApiErrorResponse(traceId, code, message, errors.stream().map(ApiErrorDetail::from).toList());
    }
}
