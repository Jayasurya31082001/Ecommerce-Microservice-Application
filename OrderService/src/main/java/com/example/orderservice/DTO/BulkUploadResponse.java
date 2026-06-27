package com.example.orderservice.DTO;

public record BulkUploadResponse( String batchId,
                                  String status,
                                  int totalRows,
                                  String message) {

}
