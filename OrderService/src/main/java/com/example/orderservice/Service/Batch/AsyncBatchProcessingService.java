package com.example.orderservice.Service.Batch;

import com.example.orderservice.DTO.BatchOrderCreationResultDTO;
import com.example.orderservice.DTO.BatchValidationResultDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AsyncBatchProcessingService {

    private final BulkValidationBatchService validationBatchService;
    private final BulkOrderCreationBatchService orderCreationBatchService;


    /**
     * Async method to process batch validation and order creation
     * Automatically runs validation after upload, then order creation
     * Also reduces product quantities after validation
     *
     * @param batchId The batch ID to process
     */
    @Async("asyncExecutor")
    public void processFullBatchAsync(String batchId) {
        try {
            System.out.println("Starting async batch processing for batch: " + batchId);

            // Phase 1: Validation
            System.out.println("Phase 1: Validating batch " + batchId);
            BatchValidationResultDTO validationResult = validationBatchService.validateBatch(batchId);
            System.out.println("Validation completed. Valid: " + validationResult.getValidatedLines() +
                    ", Failed: " + validationResult.getFailedLines());

            // Phase 2: Order Creation (only if there are validated lines)
            if (validationResult.getValidatedLines() > 0) {
                System.out.println("Phase 2: Creating orders from validated lines for batch " + batchId);
                BatchOrderCreationResultDTO orderResult = orderCreationBatchService.createOrdersFromBatch(batchId);
                System.out.println("Order creation completed. Created: " + orderResult.getCreatedLines() +
                        ", Failed: " + orderResult.getFailedLines());
            } else {
                System.out.println("No validated lines to create orders. Batch processing complete.");
            }

            System.out.println("Async batch processing completed for batch: " + batchId);
        } catch (Exception e) {
            System.out.println("Error during async batch processing for batch " + batchId + ": " + e.getMessage());
            e.printStackTrace();
        }
    }
}

