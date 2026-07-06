# Bulk Order Processing - Two-Phase Batch Implementation

## Overview

This document describes the two-phase batch processing system for bulk orders. After a bulk order file is uploaded, the system processes it in two sequential phases:

1. **Validation Batch** - Validates all pending order lines
2. **Order Creation Batch** - Creates orders from validated lines

---

## Architecture

### Phase 1: Validation Batch

**Service:** `BulkValidationBatchService`

**Purpose:** Validates each line in the batch to ensure:
- User exists (via UserAuthService)
- Product exists (via ProductCategoryService)
- Product has sufficient quantity in stock

**Workflow:**
1. Receives batch ID and updates batch status to `VALIDATION_IN_PROGRESS`
2. Fetches all lines with status `PENDING`
3. For each line:
   - Calls UserAuthService to verify user exists
   - Calls ProductCategoryService to verify product exists and check stock
   - Records validation errors if any
   - Updates line status to `VALIDATED` or `VALIDATION_FAILED`
4. Updates batch with:
   - Batch status: `VALIDATION_COMPLETED`
   - Success row count (validated lines)
   - Failed row count (invalid lines)

**Endpoint:**
```http
POST /v1/bulk-orders/{batchId}/validate
```

**Response:**
```json
{
  "batchId": "BATCH-ABC123DEF456",
  "totalLines": 100,
  "validatedLines": 95,
  "failedLines": 5,
  "results": [
    {
      "bulkOrderLineId": 1,
      "userId": 101,
      "productId": 201,
      "quantity": 5,
      "isValid": true,
      "errors": []
    },
    {
      "bulkOrderLineId": 2,
      "userId": 102,
      "productId": 202,
      "quantity": 10,
      "isValid": false,
      "errors": ["Insufficient product quantity. Required: 10, Available: 8"]
    }
  ]
}
```

---

### Phase 2: Order Creation Batch

**Service:** `BulkOrderCreationBatchService`

**Purpose:** Creates orders from validated lines

**Workflow:**
1. Receives batch ID and updates batch status to `ORDER_CREATION_IN_PROGRESS`
2. Fetches all lines with status `VALIDATED`
3. Groups lines by `userId` (so each user gets one order with multiple line items)
4. For each user group:
   - Fetches product details for each line item
   - Calculates line item subtotals (product price × quantity)
   - Calculates order total amount
   - Creates Order entity with all line items
   - Updates all lines with:
     - Status: `ORDER_CREATED`
     - Associated Order ID
5. Updates batch with:
   - Batch status: `ORDER_CREATION_COMPLETED`
   - Success row count (lines in created orders)
   - Failed row count (lines with errors)

**Endpoint:**
```http
POST /v1/bulk-orders/{batchId}/create-orders
```

**Response:**
```json
{
  "batchId": "BATCH-ABC123DEF456",
  "totalLines": 95,
  "createdLines": 95,
  "failedLines": 0,
  "results": [
    {
      "bulkOrderLineId": 1,
      "userId": 101,
      "productId": 201,
      "orderId": 501,
      "isCreated": true,
      "error": null
    }
  ]
}
```

---

## Data Model Updates

### Status Enums

**LineStatus** - Lifecycle of a bulk order line:
- `PENDING` → Initial state after upload
- `VALIDATED` → Passed validation checks
- `VALIDATION_FAILED` → Failed validation
- `ORDER_CREATED` → Successfully created order
- `ORDER_FAILED` → Failed to create order

**BatchStatus** - Lifecycle of a batch:
- `UPLOADED` → File uploaded
- `VALIDATION_IN_PROGRESS` → Currently validating
- `VALIDATION_COMPLETED` → Validation phase done
- `ORDER_CREATION_IN_PROGRESS` → Currently creating orders
- `ORDER_CREATION_COMPLETED` → Order creation phase done

### Model Updates

**BulkOrderLine** - New field relationships:
- Now links to Order via foreign key
- Stores validation/creation error messages

**BulkOrderBatch** - Enhanced tracking:
- Batch status updated through both phases
- Success/failed row counts reflect latest phase

---

## API Integration

### UserAuthService Integration

**Validation Purpose:** Verify user exists before creating order

```
GET {userauth.url}/v1/user/{userId}
```

**Error Handling:**
- If user not found: Line marked as `VALIDATION_FAILED` with error message
- If service unavailable: Batch processing halts with exception

### ProductCategoryService Integration

**Validation Purpose:** 
- Verify product exists
- Check stock availability
- Fetch product price for order total calculation

```
GET {productcategory.url}/v1/product/{productId}
```

**Fields Used:**
- `quantity`: Stock availability check
- `price`: Calculate line item subtotal

**Error Handling:**
- If product not found: Line marked as `VALIDATION_FAILED`
- If insufficient stock: Line marked as `VALIDATION_FAILED` with specific error
- If service unavailable: Batch processing halts with exception

---

## Implementation Details

### BulkValidationBatchService

**Key Methods:**

1. `validateBatch(String batchId)` - Main validation orchestrator
   - Transactional method
   - Updates batch and line statuses in database
   - Returns validation results DTO

2. `validateLine(BulkOrderLine line)` - Validates single line
   - Returns LineItemValidationResult with isValid flag and errors list

3. `validateUserExists(Long userId)` - Checks user existence
   - Calls UserAuthService via RestTemplate
   - Returns boolean

4. `validateProductExists(Long productId)` - Checks product and stock
   - Calls ProductCategoryService via RestTemplate
   - Returns ProductResponseDTO or null

### BulkOrderCreationBatchService

**Key Methods:**

1. `createOrdersFromBatch(String batchId)` - Main order creation orchestrator
   - Transactional method
   - Groups lines by userId
   - Creates one order per user
   - Updates batch and line statuses

2. `createOrderForUser(Long userId, List<BulkOrderLine> userLines)` - Creates order for user
   - Creates Order entity
   - Creates LineItem entities for each line
   - Calculates totals (line subtotals and order total)
   - Persists to database

3. `getProductDetails(Long productId)` - Fetches product details
   - Calls ProductCategoryService via RestTemplate
   - Returns ProductResponseDTO with price information

### BulkOrderBatchController

**Endpoints:**

1. **Validation Endpoint**
   ```
   POST /v1/bulk-orders/{batchId}/validate
   ```
   - Triggers validation batch
   - Returns BatchValidationResultDTO

2. **Order Creation Endpoint**
   ```
   POST /v1/bulk-orders/{batchId}/create-orders
   ```
   - Triggers order creation batch
   - Returns BatchOrderCreationResultDTO

---

## Error Handling

### Validation Errors

Lines are marked as `VALIDATION_FAILED` with specific error messages:
- "User not found with ID: {userId}"
- "Product not found with ID: {productId}"
- "Insufficient product quantity. Required: {required}, Available: {available}"

### Order Creation Errors

Lines are marked as `ORDER_FAILED` if:
- Product details cannot be fetched
- Database save operation fails
- Unexpected exceptions occur

Errors are captured and included in the response DTO.

---

## Transaction Management

Both batch services use `@Transactional` annotation to ensure:
- Batch status updates are atomic
- Line status updates are atomic
- Order creation is atomic
- Database consistency is maintained

If any exception occurs, the transaction rolls back.

---

## REST Client Configuration

The system uses RestTemplate configured in `RestTemplateConfig`:

```java
@Bean
public RestTemplate createRestTemplate(){
    return new RestTemplate(new HttpComponentsClientHttpRequestFactory());
}
```

RestTemplateAPIClient provides generic methods:
- `getRequest()` - GET requests
- `postRequest()` - POST requests
- `putRequest()` - PUT requests
- `patchRequest()` - PATCH requests
- `deleteRequest()` - DELETE requests

---

## Usage Workflow

### Step 1: Upload Bulk Order File

```http
POST /v1/bulk-orders/upload
Content-Type: multipart/form-data

file: orders.xlsx
```

Response: `{ "batchId": "BATCH-ABC123DEF456", ... }`

### Step 2: Validate Batch

```http
POST /v1/bulk-orders/BATCH-ABC123DEF456/validate
```

Response: Validation results with validated and failed lines

### Step 3: Create Orders

```http
POST /v1/bulk-orders/BATCH-ABC123DEF456/create-orders
```

Response: Order creation results with created and failed lines

---

## Configuration

Add these properties to `application.properties`:

```properties
# Service URLs
userauth.url=http://localhost:8091
productcategory.url=http://localhost:8092
```

---

## DTOs

### Input/Output DTOs

1. **BatchValidationResultDTO** - Validation batch results
   - batchId: String
   - totalLines: int
   - validatedLines: int
   - failedLines: int
   - results: List<LineItemValidationResult>

2. **BatchOrderCreationResultDTO** - Order creation results
   - batchId: String
   - totalLines: int
   - createdLines: int
   - failedLines: int
   - results: List<LineOrderCreationResultDTO>

3. **LineItemValidationResult** - Single line validation result
   - bulkOrderLineId: Long
   - userId: Long
   - productId: Long
   - quantity: Integer
   - isValid: boolean
   - errors: List<String>

4. **LineOrderCreationResultDTO** - Single line order creation result
   - bulkOrderLineId: Long
   - userId: Long
   - productId: Long
   - orderId: Long
   - isCreated: boolean
   - error: String

---

## Future Enhancements

1. **Async Processing** - Use Spring's @Async for non-blocking batch processing
2. **Scheduled Tasks** - Automatically trigger validation/order creation at intervals
3. **Retry Logic** - Implement retry mechanism for transient failures
4. **Audit Logging** - Store validation/creation history
5. **Email Notifications** - Notify users of batch completion status
6. **Partial Failure Handling** - Continue processing even if some user orders fail
7. **Progress Tracking** - Real-time batch processing progress via WebSocket

---

## Testing

### Unit Tests Should Cover:
- Validation logic for each user/product scenario
- Order creation with multiple line items per user
- Error handling and exception propagation
- Status enum transitions

### Integration Tests Should Cover:
- End-to-end validation batch
- End-to-end order creation batch
- RestTemplate calls to external services
- Database transaction rollback on errors

---

## Summary

This two-phase batch processing system provides:

✅ **Separation of Concerns** - Validation and order creation are independent phases
✅ **Data Integrity** - Transactional operations ensure consistency
✅ **Error Visibility** - Detailed error messages for troubleshooting
✅ **Scalability** - Can handle large bulk uploads with status tracking
✅ **External Integration** - Seamlessly integrates with UserAuth and ProductCategory services
✅ **REST API** - Simple HTTP endpoints to trigger batch processing

