package com.example.orderservice.Exception;

import com.example.orderservice.DTO.BulkOrderValidationError;

import java.util.List;

public class BulkOrderValidationException extends RuntimeException{

    private final String errorCode;
    private final List<BulkOrderValidationError> errors;

    public BulkOrderValidationException(String errorCode, String message, List<BulkOrderValidationError> errors) {
        super(message);
        this.errorCode = errorCode;
        this.errors = errors;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public List<BulkOrderValidationError> getErrors() {
        return errors;
    }

}
