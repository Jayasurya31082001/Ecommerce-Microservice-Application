package com.example.orderservice.Service.Batch;

import com.example.orderservice.Client.RestTemplateAPIClient;
import com.example.orderservice.DTO.BatchValidationResultDTO;
import com.example.orderservice.DTO.LineItemValidationResult;
import com.example.orderservice.DTO.ProductResponseDTO;
import com.example.orderservice.DTO.UserResponseDTO;
import com.example.orderservice.Model.BatchStatus;
import com.example.orderservice.Model.BulkOrderBatch;
import com.example.orderservice.Model.BulkOrderLine;
import com.example.orderservice.Model.LineStatus;
import com.example.orderservice.Repository.BulkOrderBatchRepository;
import com.example.orderservice.Repository.BulkOrderLineRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class BulkValidationBatchService {

    private final BulkOrderBatchRepository batchRepository;
    private final BulkOrderLineRepository lineRepository;
    private final RestTemplateAPIClient restTemplateAPIClient;

    @Value("${userauth.url}")
    private String userAuthUrl;

    @Value("${productcategory.url}")
    private String productCategoryUrl;

    /**
     * Validates all pending lines in a batch
     * Updates line status to VALIDATED or VALIDATION_FAILED
     * Updates batch status to VALIDATION_IN_PROGRESS then VALIDATION_COMPLETED
     *
     * @param batchId The batch ID to validate
     * @return BatchValidationResultDTO with validation results
     */
    @Transactional
    public BatchValidationResultDTO validateBatch(String batchId) {
        System.out.println("Starting validation for batch: " + batchId);

        // Update batch status to IN_PROGRESS
        Optional<BulkOrderBatch> batchOptional = batchRepository.findByBatchId(batchId);
        int counter=0;
        while (!batchOptional.isPresent() && counter<3) {
           batchOptional=batchRepository.findByBatchId(batchId);
           counter++;

        }
        if(!batchOptional.isPresent()) {throw new RuntimeException("Batch not found with ID: " + batchId);}


        BulkOrderBatch batch = batchOptional.get();
        batch.setBatchStatus(BatchStatus.VALIDATION_IN_PROGRESS);
        batchRepository.save(batch);

        // Get all pending lines
        List<BulkOrderLine> pendingLines = lineRepository.findByBatchIdAndLineStatus(batchId, LineStatus.PENDING);

        List<LineItemValidationResult> results = new ArrayList<>();
        int validatedCount = 0;
        int failedCount = 0;

        for (BulkOrderLine line : pendingLines) {
            try {
                LineItemValidationResult validationResult = validateLine(line);
                results.add(validationResult);

                if (validationResult.isValid()) {
                    line.setLineStatus(LineStatus.VALIDATED);
                    line.setErrorMessage(null);
                    validatedCount++;
                    System.out.println("Line " + line.getId() + " validated successfully");
                } else {
                    line.setLineStatus(LineStatus.VALIDATION_FAILED);
                    line.setErrorMessage(String.join("; ", validationResult.getErrors()));
                    failedCount++;
                    System.out.println("Line " + line.getId() + " validation failed: " + line.getErrorMessage());
                }

                lineRepository.save(line);
            } catch (Exception e) {
                System.out.println("Error validating line: " + line.getId() + ", error: " + e.getMessage());
                line.setLineStatus(LineStatus.VALIDATION_FAILED);
                line.setErrorMessage("Validation error: " + e.getMessage());
                failedCount++;
                lineRepository.save(line);
                results.add(LineItemValidationResult.builder()
                        .bulkOrderLineId(line.getId())
                        .userId(line.getUserId())
                        .productId(line.getProductId())
                        .quantity(line.getQuantity())
                        .isValid(false)
                        .errors(List.of(e.getMessage()))
                        .build());
            }
        }

        // Update batch status to COMPLETED
        batch.setBatchStatus(BatchStatus.VALIDATION_COMPLETED);
        batch.setSuccessRows(validatedCount);
        batch.setFailedRows(failedCount);
        batchRepository.save(batch);

        System.out.println("Validation completed for batch: " + batchId + ". Valid: " + validatedCount + ", Failed: " + failedCount);

        return BatchValidationResultDTO.builder()
                .batchId(batchId)
                .totalLines(pendingLines.size())
                .validatedLines(validatedCount)
                .failedLines(failedCount)
                .results(results)
                .build();
    }

    /**
     * Validates a single line item
     * Checks if user exists and product exists with sufficient quantity
     *
     * @param line The line to validate
     * @return LineItemValidationResult with validation status and errors
     */
    private LineItemValidationResult validateLine(BulkOrderLine line) {
        List<String> errors = new ArrayList<>();

        // Validate user
        if (!validateUserExists(line.getUserId())) {
            errors.add("User not found with ID: " + line.getUserId());
        }

        // Validate product
        ProductResponseDTO product = validateProductExists(line.getProductId());
        if (product == null) {
            errors.add("Product not found with ID: " + line.getProductId());
        } else if (product.getQuantity() < line.getQuantity()) {
            errors.add(String.format("Insufficient product quantity. Required: %d, Available: %d",
                    line.getQuantity(), product.getQuantity()));
        }  else{
            reduceProductQuantity(line.getProductId(), line.getQuantity());
        }

        boolean isValid = errors.isEmpty();

        return LineItemValidationResult.builder()
                .bulkOrderLineId(line.getId())
                .userId(line.getUserId())
                .productId(line.getProductId())
                .quantity(line.getQuantity())
                .isValid(isValid)
                .errors(errors)
                .build();
    }

    /**
     * Validates if a user exists in the UserAuthService
     *
     * @param userId The user ID to validate
     * @return true if user exists, false otherwise
     */
    private boolean validateUserExists(Long userId) {
        try {
            ResponseEntity<UserResponseDTO> response = restTemplateAPIClient.getRequest(
                    userAuthUrl + "/v1/user/{id}",
                    UserResponseDTO.class,
                    userId
            );
            return response.getStatusCode().is2xxSuccessful() && response.getBody() != null;
        } catch (Exception e) {
            System.out.println("Warn validating user " + userId + ": " + e.getMessage());
            return false;
        }
    }

    /**
     * Validates if a product exists in the ProductCategoryService
     * and retrieves product details
     *
     * @param productId The product ID to validate
     * @return ProductResponseDTO if found, null otherwise
     */
    private ProductResponseDTO validateProductExists(Long productId) {
        try {
            ResponseEntity<ProductResponseDTO> response = restTemplateAPIClient.getRequest(
                    productCategoryUrl + "/v1/product/{id}",
                    ProductResponseDTO.class,
                    productId
            );
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                return response.getBody();
            }
            return null;
        } catch (Exception e) {
            System.out.println("Warn validating product " + productId + ": " + e.getMessage());
            return null;
        }
    }

    /**
     * after validation reducing the productQuantity
     * @param productId
     * @param quantity
     */
    private void reduceProductQuantity(Long productId,int quantity){
        restTemplateAPIClient.patchRequest(productCategoryUrl+"/v1/product/"+productId+"/reduce?qty="+quantity,null,ProductResponseDTO.class);
    }
    /**
     * Retrieves all validated lines for a batch
     * Used for product quantity reduction after validation
     *
     * @param batchId The batch ID
     * @return List of validated BulkOrderLine objects
     */
    public List<BulkOrderLine> getValidatedLinesForBatch(String batchId) {
        try {
            return lineRepository.findByBatchIdAndLineStatus(batchId, LineStatus.VALIDATED);
        } catch (Exception e) {
            System.out.println("Error fetching validated lines for batch " + batchId + ": " + e.getMessage());
            return new ArrayList<>();
        }
    }
}

