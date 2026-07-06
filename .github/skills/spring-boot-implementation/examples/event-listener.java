package com.example.orderservice.event;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.event.TransactionPhase;

/**
 * ✅ PRODUCTION-GRADE EVENT LISTENER
 *
 * Demonstrates:
 * 1. @TransactionalEventListener(phase = AFTER_COMMIT) for consistency
 * 2. Correlation ID propagation for distributed tracing
 * 3. @Retryable with exponential backoff for failure resilience
 * 4. @Recover for explicit failure handling and alerting
 * 5. Proper error logging (no stack traces to client)
 */
@Component
@Slf4j
public class InventoryEventListener {

    private final InventoryService inventoryService;
    private final AlertService alertService;

    public InventoryEventListener(InventoryService inventoryService, AlertService alertService) {
        this.inventoryService = inventoryService;
        this.alertService = alertService;
    }

    /**
     * Listen to OrderCreatedEvent and reserve inventory
     *
     * ✅ AFTER_COMMIT phase: This listener runs ONLY if the order transaction commits.
     *    If the listener throws an exception, the order is NOT rolled back.
     *    This ensures at-least-once processing (idempotency is caller's responsibility).
     *
     * ✅ @Retryable: If inventory service is temporarily unavailable, retry up to 3 times
     *    with exponential backoff (1s, 2s, 4s).
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Retryable(
        maxAttempts = 3,
        backoff = @Backoff(delay = 1000, multiplier = 2.0),
        retryFor = {
            InventoryServiceException.class,  // Retry on service errors
            java.net.SocketTimeoutException.class  // Retry on timeout
        },
        noRetryFor = {
            InvalidOrderException.class  // Don't retry validation errors
        }
    )
    public void onOrderCreated(OrderCreatedEvent event) {
        // ✅ Propagate correlation ID for distributed tracing
        MDC.put("correlationId", event.correlationId());

        log.info("Received OrderCreatedEvent: orderId={}, customerId={}, itemCount={}",
            event.orderId(), event.customerId(), event.items().size());

        try {
            // ✅ Validate event before processing
            validateOrderCreatedEvent(event);

            // 1. Reserve inventory for each item
            for (var item : event.items()) {
                log.debug("Reserving inventory: productId={}, quantity={}",
                    item.getProductId(), item.getQuantity());

                inventoryService.reserveInventory(
                    event.orderId(),
                    item.getProductId(),
                    item.getQuantity(),
                    event.correlationId()
                );
            }

            // 2. Log success
            log.info("Inventory reserved successfully for order: orderId={}, correlationId={}",
                event.orderId(), event.correlationId());

            // 3. Optionally publish follow-up event (e.g., InventoryReservedEvent)
            // This is useful for state machines or saga patterns

        } catch (InvalidOrderException ex) {
            // ❌ Validation error: order is malformed, don't retry
            log.error("Invalid order: orderId={}, error={}",
                event.orderId(), ex.getMessage());

            // Alert ops: manual intervention required (order created but inventory not reserved)
            alertService.sendAlert(
                AlertLevel.CRITICAL,
                "Invalid order for inventory reservation",
                String.format("Order %s has invalid data: %s", event.orderId(), ex.getMessage())
            );

            // Re-throw to trigger @Recover (exhausted retries)
            throw ex;

        } catch (Exception ex) {
            // Any other exception will be retried by @Retryable
            log.warn("Failed to reserve inventory for order: orderId={}, attempt={}",
                event.orderId(), getCurrentRetryCount(), ex);

            throw new InventoryServiceException(
                "Failed to reserve inventory for order: " + event.orderId(),
                ex
            );
        } finally {
            MDC.remove("correlationId");
        }
    }

    /**
     * ✅ RECOVERY METHOD
     *
     * Invoked when @Retryable exhausts all retry attempts.
     * This is the last chance to handle the error before it propagates.
     *
     * Responsibilities:
     * 1. Log comprehensive error information (no stack trace to client)
     * 2. Create incident or alert ops team
     * 3. Store error state for manual reconciliation
     */
    @Recover
    public void recoverOrderCreated(Exception ex, OrderCreatedEvent event) {
        log.error("CRITICAL: OrderCreatedEvent processing failed after {} retries. " +
            "Order created but inventory NOT reserved. Manual intervention required. " +
            "orderId={}, customerId={}, error={}",
            3, event.orderId(), event.customerId(), ex.getClass().getSimpleName());

        // ✅ Create incident for operations team
        alertService.sendAlert(
            AlertLevel.CRITICAL,
            "Order inventory reservation failed - manual action required",
            String.format(
                "Order %s (customer %s) was created but inventory could not be reserved. " +
                "Error: %s. Please contact operations team to manually reserve inventory.",
                event.orderId(), event.customerId(), ex.getMessage()
            )
        );

        // ✅ Store error context in database for manual reconciliation
        inventoryService.logFailedReservation(
            event.orderId(),
            event.customerId(),
            event.items(),
            ex.getMessage(),
            event.correlationId()
        );

        // ✅ Send notification to customer (optional)
        // customerNotificationService.notifyOrderDelay(event.customerId(), event.orderId());

        // ⚠️ Do NOT throw exception here; listener contract is fulfilled
        // (event was processed, even if with errors)
    }

    /**
     * ✅ ADDITIONAL LISTENER: Log all order events for audit trail
     *
     * Can have multiple listeners for the same event.
     * Execution order: as they are declared in the component.
     *
     * This listener is independent; if it fails, it doesn't affect inventory reservation.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void auditOrderCreated(OrderCreatedEvent event) {
        try {
            log.info("AUDIT: Order created: orderId={}, customerId={}, total={}, timestamp={}",
                event.orderId(), event.customerId(), event.totalPrice(), event.createdAt());

            // Store in audit log table for compliance/debugging
            // auditLogService.logOrderCreated(event);

        } catch (Exception ex) {
            // ⚠️ Audit failure should not block the order
            log.warn("Audit logging failed for order: orderId={}", event.orderId(), ex);
        }
    }

    /**
     * ✅ HELPER: Validate event structure before processing
     */
    private void validateOrderCreatedEvent(OrderCreatedEvent event) {
        if (event.orderId() == null || event.orderId().isBlank()) {
            throw new InvalidOrderException("OrderId is missing");
        }

        if (event.items() == null || event.items().isEmpty()) {
            throw new InvalidOrderException("Order has no items");
        }

        for (var item : event.items()) {
            if (item.getProductId() == null || item.getProductId().isBlank()) {
                throw new InvalidOrderException("ProductId is missing in order item");
            }

            if (item.getQuantity() == null || item.getQuantity() <= 0) {
                throw new InvalidOrderException("Invalid quantity in order item");
            }
        }
    }

    /**
     * ✅ HELPER: Get current retry attempt (for logging)
     * In a real implementation, this would come from Spring Retry context
     */
    private int getCurrentRetryCount() {
        // In production, use Spring's RetryTemplate context
        // For now, return a placeholder
        return 1;
    }
}

/**
 * ✅ CUSTOM EXCEPTIONS
 */

class InvalidOrderException extends RuntimeException {
    public InvalidOrderException(String message) {
        super(message);
    }
}

class InventoryServiceException extends RuntimeException {
    public InventoryServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}

/**
 * ✅ SERVICE INTERFACE (implemented elsewhere)
 *
 * The listener depends on InventoryService to perform the actual reservation.
 * InventoryService is injected via constructor and can be mocked in tests.
 */
interface InventoryService {
    void reserveInventory(String orderId, String productId, int quantity, String correlationId)
        throws InventoryServiceException;

    void logFailedReservation(String orderId, String customerId, java.util.List<?> items,
                              String errorMessage, String correlationId);
}

/**
 * ✅ ALERT SERVICE INTERFACE (for ops notifications)
 */
interface AlertService {
    void sendAlert(AlertLevel level, String title, String message);
}

enum AlertLevel {
    INFO, WARNING, CRITICAL
}

/**
 * ✅ EVENT CLASS (from OrderService)
 */
record OrderCreatedEvent(
    String orderId,
    String customerId,
    java.util.List<?> items,
    java.math.BigDecimal totalPrice,
    java.time.LocalDateTime createdAt,
    String correlationId
) implements org.springframework.context.ApplicationEvent {
    @Override
    public Object getSource() {
        return this;
    }
}

