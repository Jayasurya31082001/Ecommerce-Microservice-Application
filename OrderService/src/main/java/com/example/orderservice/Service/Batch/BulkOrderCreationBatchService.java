package com.example.orderservice.Service.Batch;

import com.example.orderservice.Client.RestTemplateAPIClient;
import com.example.orderservice.DTO.BatchOrderCreationResultDTO;
import com.example.orderservice.DTO.LineOrderCreationResultDTO;
import com.example.orderservice.DTO.ProductResponseDTO;
import com.example.orderservice.Model.BatchStatus;
import com.example.orderservice.Model.BulkOrderBatch;
import com.example.orderservice.Model.BulkOrderLine;
import com.example.orderservice.Model.LineStatus;
import com.example.orderservice.Model.LineItem;
import com.example.orderservice.Model.Order;
import com.example.orderservice.Model.OrderStatus;
import com.example.orderservice.Repository.BulkOrderBatchRepository;
import com.example.orderservice.Repository.BulkOrderLineRepository;
import com.example.orderservice.Repository.OrderRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BulkOrderCreationBatchService {

    private final BulkOrderBatchRepository batchRepository;
    private final BulkOrderLineRepository lineRepository;
    private final OrderRepository orderRepository;
    private final RestTemplateAPIClient restTemplateAPIClient;

    @Value("${productcategory.url}")
    private String productCategoryUrl;

    /**
     * Creates orders from validated bulk order lines
     * Groups lines by userId and creates one order per user
     * Updates line status to ORDER_CREATED or ORDER_FAILED
     * Updates batch status to ORDER_CREATION_IN_PROGRESS then ORDER_CREATION_COMPLETED
     *
     * @param batchId The batch ID to process
     * @return BatchOrderCreationResultDTO with order creation results
     */
    @Transactional
    public BatchOrderCreationResultDTO createOrdersFromBatch(String batchId) {
        System.out.println("Starting order creation for batch: " + batchId);

        // Update batch status to IN_PROGRESS
        Optional<BulkOrderBatch> batchOptional = batchRepository.findByBatchId(batchId);
        if (!batchOptional.isPresent()) {
            throw new RuntimeException("Batch not found with ID: " + batchId);
        }

        BulkOrderBatch batch = batchOptional.get();
        batch.setBatchStatus(BatchStatus.ORDER_CREATION_IN_PROGRESS);
        batchRepository.save(batch);

        // Get all validated lines
        List<BulkOrderLine> validatedLines = lineRepository.findByBatchIdAndLineStatus(batchId, LineStatus.VALIDATED);

        // Group lines by userId
        java.util.Map<Long, List<BulkOrderLine>> linesByUser = validatedLines.stream()
                .collect(Collectors.groupingBy(BulkOrderLine::getUserId));

        List<LineOrderCreationResultDTO> results = new ArrayList<>();
        int createdCount = 0;
        int failedCount = 0;

        for (java.util.Map.Entry<Long, List<BulkOrderLine>> entry : linesByUser.entrySet()) {
            Long userId = entry.getKey();
            List<BulkOrderLine> userLines = entry.getValue();

            try {
                Order order = createOrderForUser(userId, userLines);
                createdCount += userLines.size();
                System.out.println("Order created for user " + userId + " with " + userLines.size() + " line items. Order ID: " + order.getId());

                // Update all lines with order created status
                for (BulkOrderLine line : userLines) {
                    line.setLineStatus(LineStatus.ORDER_CREATED);
                    line.setOrder(order);
                    line.setErrorMessage(null);
                    lineRepository.save(line);

                    results.add(LineOrderCreationResultDTO.builder()
                            .bulkOrderLineId(line.getId())
                            .userId(userId)
                            .productId(line.getProductId())
                            .orderId(order.getId())
                            .isCreated(true)
                            .error(null)
                            .build());
                }
            } catch (Exception e) {
                System.out.println("Error creating order for user " + userId + ": " + e.getMessage());
                failedCount += userLines.size();

                // Update all lines with order failed status
                for (BulkOrderLine line : userLines) {
                    line.setLineStatus(LineStatus.ORDER_FAILED);
                    line.setErrorMessage("Order creation failed: " + e.getMessage());
                    lineRepository.save(line);

                    results.add(LineOrderCreationResultDTO.builder()
                            .bulkOrderLineId(line.getId())
                            .userId(userId)
                            .productId(line.getProductId())
                            .orderId(null)
                            .isCreated(false)
                            .error(e.getMessage())
                            .build());
                }
            }
        }

        // Update batch status to COMPLETED
        batch.setBatchStatus(BatchStatus.ORDER_CREATION_COMPLETED);
        batch.setSuccessRows(createdCount);
        batch.setFailedRows(batch.getFailedRows() + failedCount);
        batchRepository.save(batch);

        System.out.println("Order creation completed for batch: " + batchId + ". Created: " + createdCount + ", Failed: " + failedCount);

        return BatchOrderCreationResultDTO.builder()
                .batchId(batchId)
                .totalLines(validatedLines.size())
                .createdLines(createdCount)
                .failedLines(failedCount)
                .results(results)
                .build();
    }

    /**
     * Creates an order for a specific user from their bulk order lines
     * Calculates total amount based on product prices and quantities
     *
     * @param userId The user ID
     * @param userLines The list of bulk order lines for this user
     * @return The created Order
     */
    private Order createOrderForUser(Long userId, List<BulkOrderLine> userLines) {
        Order order = new Order();
        order.setOrderNumber(generateOrderNumber());
        order.setUserId(userId);
        order.setOrderStatus(OrderStatus.CONFIRMED);

        List<LineItem> lineItems = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;

        for (BulkOrderLine bulkLine : userLines) {
            ProductResponseDTO product = getProductDetails(bulkLine.getProductId());

            LineItem lineItem = new LineItem();
            lineItem.setOrder(order);
            lineItem.setProductId(bulkLine.getProductId());
            lineItem.setQuantity(bulkLine.getQuantity());
            lineItem.setUnitPrice(product.getPrice());

            BigDecimal subTotal = product.getPrice().multiply(BigDecimal.valueOf(bulkLine.getQuantity()));
            lineItem.setSubTotal(subTotal);

            lineItems.add(lineItem);
            totalAmount = totalAmount.add(subTotal);
        }

        order.setLineItems(lineItems);
        order.setTotalAmount(totalAmount);

        return orderRepository.save(order);
    }

    /**
     * Retrieves product details from the ProductCategoryService
     *
     * @param productId The product ID
     * @return ProductResponseDTO with product details
     * @throws RuntimeException if product is not found
     */
    private ProductResponseDTO getProductDetails(Long productId) {
        try {
            ResponseEntity<ProductResponseDTO> response = restTemplateAPIClient.getRequest(
                    productCategoryUrl + "/v1/product/{id}",
                    ProductResponseDTO.class,
                    productId
            );
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                return response.getBody();
            }
            throw new RuntimeException("Product not found with ID: " + productId);
        } catch (Exception e) {
            System.out.println("Error fetching product details for product " + productId + ": " + e.getMessage());
            throw new RuntimeException("Failed to fetch product details for ID: " + productId, e);
        }
    }

    private String generateOrderNumber() {
        return  UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
    }
}

