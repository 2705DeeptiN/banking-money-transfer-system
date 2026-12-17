package com.banking.exception;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class ApiExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    record ApiError(Instant timestamp, int status, String code, String message,
                    String path, Map<String, String> fieldErrors) {}

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    ApiError validation(MethodArgumentNotValidException error, HttpServletRequest request) {
        var fields = new LinkedHashMap<String, String>();
        error.getBindingResult().getFieldErrors().forEach(field ->
                fields.putIfAbsent(field.getField(), field.getDefaultMessage()));
        return new ApiError(Instant.now(), 400, "VALIDATION_ERROR", "Request validation failed.",
                request.getRequestURI(), fields);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> handle(Exception error, HttpServletRequest request) {
        int status = error instanceof ErrorResponse response ? response.getStatusCode().value() : 500;
        boolean serverError = status >= 500;
        if (serverError) {
            log.error("Request failed", error);
        }
        return ResponseEntity.status(status).body(new ApiError(Instant.now(), status,
                serverError ? "INTERNAL_ERROR" : "REQUEST_ERROR",
                serverError ? "Unexpected server error." : "Request could not be processed.",
                request.getRequestURI(), Map.of()));
    }
}
