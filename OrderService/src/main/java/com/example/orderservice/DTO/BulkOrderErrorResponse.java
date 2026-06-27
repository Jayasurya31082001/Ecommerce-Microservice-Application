package com.example.orderservice.DTO;

import java.util.List;

public record BulkOrderErrorResponse(String errorCode,
                            String message,
                            int failedRowCount,
                            List<BulkOrderValidationError> errors) {
}
