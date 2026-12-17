package com.banking.exception;

import com.banking.account.service.AccountException;
import com.banking.transaction.service.TransactionNotFoundException;
import com.banking.transfer.service.TransferException;
import com.banking.auth.service.AuthException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class ApiExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(AccountException.class)
    ResponseEntity<ApiError> account(AccountException error, HttpServletRequest request) {
        int status = error.reason.status;
        return ResponseEntity.status(status).body(ApiError.of(status, error.reason.name(),
                error.getMessage(), request.getRequestURI()));
    }

    @ExceptionHandler(TransactionNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    ApiError missingTransaction(TransactionNotFoundException error, HttpServletRequest request) {
        return ApiError.of(404, "TRANSACTION_NOT_FOUND", error.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(TransferException.class)
    ResponseEntity<ApiError> transfer(TransferException error, HttpServletRequest request) {
        int status = error.reason.status;
        return ResponseEntity.status(status).body(ApiError.of(status, error.reason.name(),
                error.getMessage(), request.getRequestURI()));
    }

    @ExceptionHandler(AuthException.class)
    ResponseEntity<ApiError> auth(AuthException error, HttpServletRequest request) {
        int status = error.reason.status;
        return ResponseEntity.status(status).body(ApiError.of(status, error.reason.name(),
                error.getMessage(), request.getRequestURI()));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    ApiError parameter(MethodArgumentTypeMismatchException error, HttpServletRequest request) {
        return ApiError.of(400, "VALIDATION_ERROR", "Invalid request parameter.", request.getRequestURI());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    ApiError unreadable(HttpMessageNotReadableException error, HttpServletRequest request) {
        return ApiError.of(400, "VALIDATION_ERROR", "Invalid JSON request.", request.getRequestURI());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    ApiError validation(MethodArgumentNotValidException error, HttpServletRequest request) {
        var fields = new LinkedHashMap<String, String>();
        error.getBindingResult().getFieldErrors().forEach(field ->
                fields.putIfAbsent(field.getField().equals("passwordLengthValid") ? "password" : field.getField(), field.getDefaultMessage()));
        return new ApiError(Instant.now(), 400, "VALIDATION_ERROR", "Request validation failed.",
                request.getRequestURI(), fields);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> handle(Exception error, HttpServletRequest request) {
        int status = error instanceof ErrorResponse response ? response.getStatusCode().value() : 500;
        boolean serverError = status >= 500;
        if (serverError) {
            log.error("Request failed with {}", error.getClass().getSimpleName());
        }
        return ResponseEntity.status(status).body(new ApiError(Instant.now(), status,
                serverError ? "INTERNAL_ERROR" : "REQUEST_ERROR",
                serverError ? "Unexpected server error." : "Request could not be processed.",
                request.getRequestURI(), Map.of()));
    }
}
