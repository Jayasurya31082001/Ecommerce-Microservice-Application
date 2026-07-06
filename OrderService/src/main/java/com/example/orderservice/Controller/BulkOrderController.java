package com.example.orderservice.Controller;

import com.example.orderservice.DTO.BatchOrderCreationResultDTO;
import com.example.orderservice.DTO.BatchValidationResultDTO;
import com.example.orderservice.DTO.BulkUploadResponse;
import com.example.orderservice.Service.Batch.BulkOrderCreationBatchService;
import com.example.orderservice.Service.Batch.BulkValidationBatchService;
import com.example.orderservice.Service.IBulkOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/bulkorder")
@Tag(name = "Bulk Order Controller", description = "APIs for managing bulk orders")
@RequiredArgsConstructor
public class BulkOrderController {
    private  final IBulkOrderService bulkOrderService;

    @GetMapping("/Template")
    @Operation(description = "Download the bulk order template")
    public ResponseEntity<byte[]> downloadBulkOrderTemplate() throws IOException {
      byte[] template =  bulkOrderService.downloadTemplate();
      return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=bulkorderTemplate.xlsx").body(template);
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(description = "upload the bulk orders for processing")
    public ResponseEntity<BulkUploadResponse> upload(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bulkOrderService.upload(file));
    }

    @GetMapping("/batch/{batchId}")
    @Operation(description = "Download the bulk order report by batch id.")
    public ResponseEntity<byte[]> downloadOrderReportBatchId(@PathVariable String batchId) throws IOException {
        byte[] template = bulkOrderService.downloadReportByBatchId(batchId);
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename="+batchId+".xlsx").body(template);
    }

    private final BulkValidationBatchService validationBatchService;
    private final BulkOrderCreationBatchService orderCreationBatchService;

    /**
     * Validates all pending lines in a batch
     * Checks if users and products exist, and if products have sufficient quantity
     * Updates line status to VALIDATED or VALIDATION_FAILED
     *
     * @param batchId The batch ID to validate
     * @return BatchValidationResultDTO with validation results
     */
    @PostMapping("/{batchId}/validate")
    @Operation(
            summary = "Validate bulk order batch",
            description = "Validates all pending lines in a batch. Checks user existence, product availability, and stock quantity.",
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Batch validation completed",
                            content = @Content(schema = @Schema(implementation = BatchValidationResultDTO.class))
                    ),
                    @ApiResponse(responseCode = "404", description = "Batch not found"),
                    @ApiResponse(responseCode = "500", description = "Internal server error")
            }
    )
    public ResponseEntity<BatchValidationResultDTO> validateBatch(
            @Parameter(description = "The batch ID to validate", example = "BATCH-ABC123DEF456")
            @PathVariable String batchId) {
        System.out.println("Received validation request for batch: " + batchId);
        try {
            BatchValidationResultDTO result = validationBatchService.validateBatch(batchId);
            System.out.println("Validation completed for batch: " + batchId + ". Valid: " + result.getValidatedLines() + ", Failed: " + result.getFailedLines());
            return ResponseEntity.ok(result);
        } catch (RuntimeException e) {
            System.out.println("Error validating batch " + batchId + ": " + e.getMessage());
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        } catch (Exception e) {
            System.out.println("Unexpected error while validating batch " + batchId + ": " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Creates orders from validated lines in a batch
     * Groups lines by user ID and creates one order per user with their line items
     * Updates line status to ORDER_CREATED or ORDER_FAILED
     *
     * @param batchId The batch ID to process
     * @return BatchOrderCreationResultDTO with order creation results
     */
    @PostMapping("/{batchId}/create-orders")
    @Operation(
            summary = "Create orders from validated batch",
            description = "Creates orders from all validated lines in a batch. Groups lines by user and creates one order per user with multiple line items.",
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Order creation completed",
                            content = @Content(schema = @Schema(implementation = BatchOrderCreationResultDTO.class))
                    ),
                    @ApiResponse(responseCode = "404", description = "Batch not found"),
                    @ApiResponse(responseCode = "500", description = "Internal server error")
            }
    )
    public ResponseEntity<BatchOrderCreationResultDTO> createOrdersFromBatch(
            @Parameter(description = "The batch ID to process", example = "BATCH-ABC123DEF456")
            @PathVariable String batchId) {
        System.out.println("Received order creation request for batch: " + batchId);
        try {
            BatchOrderCreationResultDTO result = orderCreationBatchService.createOrdersFromBatch(batchId);
            System.out.println("Order creation completed for batch: " + batchId + ". Created: " + result.getCreatedLines() + ", Failed: " + result.getFailedLines());
            return ResponseEntity.ok(result);
        } catch (RuntimeException e) {
            System.out.println("Error creating orders for batch " + batchId + ": " + e.getMessage());
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        } catch (Exception e) {
            System.out.println("Unexpected error while creating orders for batch " + batchId + ": " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}
