package com.example.orderservice.DTO;

public record BulkOrderValidationError(int rowNumber,
                              String field,
                              String message) {
}
