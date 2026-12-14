package com.sigi.aicalculator.controller.dto;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.sigi.aicalculator.exception.ValidationError;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiErrorDetail(String field, String code, String message, String rejectedValue,
                             @JsonIgnore Map<String, Object> attributes) {

    public ApiErrorDetail {
        attributes = Map.copyOf(attributes);
    }

    @JsonAnyGetter
    public Map<String, Object> details() {
        return attributes;
    }

    public static ApiErrorDetail from(ValidationError error) {
        return new ApiErrorDetail(error.field(), error.code(), error.message(), error.rejectedValue(), error.details());
    }
}
