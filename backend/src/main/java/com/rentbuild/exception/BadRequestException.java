package com.rentbuild.exception;

import java.util.Map;

import org.springframework.http.HttpStatus;

public class BadRequestException extends ApiException {

    private final Map<String, String> fieldErrors;

    public BadRequestException(String message) {
        this(message, Map.of());
    }

    public BadRequestException(String message, Map<String, String> fieldErrors) {
        super(HttpStatus.BAD_REQUEST, message);
        this.fieldErrors = fieldErrors;
    }

    public static BadRequestException field(String field, String message) {
        return new BadRequestException(message, Map.of(field, message));
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
