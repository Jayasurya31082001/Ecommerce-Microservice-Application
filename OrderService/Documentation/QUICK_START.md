# Quick Start Guide - Bulk Order Batch Processing

## What Was Implemented

A complete two-phase batch processing system for bulk orders:

### Phase 1: Validation Batch
- Validates user existence
- Validates product existence and stock availability
- Updates line status based on validation results
- Returns detailed validation report

### Phase 2: Order Creation Batch
- Creates orders from validated lines
- Groups lines by user (one order per user)
- Calculates order totals automatically
- Handles failures gracefully

---

## Files Created

### Services
- `Service/Batch/BulkValidationBatchService.java` - Handles validation phase
- `Service/Batch/BulkOrderCreationBatchService.java` - Handles order creation phase

### Controllers
- `Controller/BulkOrderBatchController.java` - REST endpoints

### DTOs
- `DTO/BatchValidationResultDTO.java` - Validation results
- `DTO/BatchOrderCreationResultDTO.java` - Order creation results
- `DTO/LineItemValidationResult.java` - Single line validation result
- `DTO/LineOrderCreationResultDTO.java` - Single line order result
- `DTO/ValidationErrorDTO.java` - Error details

### Models (Updated)
- `Model/LineStatus.java` - Added statuses: VALIDATED, VALIDATION_FAILED, ORDER_CREATED, ORDER_FAILED
- `Model/BatchStatus.java` - Added statuses: VALIDATION_IN_PROGRESS, VALIDATION_COMPLETED, ORDER_CREATION_IN_PROGRESS, ORDER_CREATION_COMPLETED

### Repositories (Updated)
- `Repository/BulkOrderLineRepository.java` - Added query methods
- `Repository/BulkOrderBatchRepository.java` - Added findByBatchId method

---

## How to Use

### Step 1: Upload Bulk Order File

Upload an Excel file with columns: userId, productId, quantity

```bash
curl -X POST http://localhost:8093/v1/bulk-orders/upload \
  -F "file=@orders.xlsx"
```

Response:
```json
{
  "batchId": "BATCH-ABC123DEF456",
  "batchStatus": "UPLOADED",
  "successRows": 100,
  "message": "Bulk order file uploaded successfully"
}
```

### Step 2: Validate the Batch

```bash
curl -X POST http://localhost:8093/v1/bulk-orders/BATCH-ABC123DEF456/validate
```

Response:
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

### Step 3: Create Orders

```bash
curl -X POST http://localhost:8093/v1/bulk-orders/BATCH-ABC123DEF456/create-orders
```

Response:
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

## Key Features

✅ **User Validation** - Verifies users exist via UserAuthService
✅ **Product Validation** - Verifies products exist and checks stock via ProductCategoryService
✅ **Automatic Grouping** - Groups lines by user for efficient order creation
✅ **Error Tracking** - Captures detailed error messages for each failed line
✅ **Status Management** - Complete lifecycle tracking from PENDING to ORDER_CREATED
✅ **Transactional Safety** - All operations are transactional
✅ **REST API** - Simple HTTP endpoints to trigger batch processing

---

## Validation Errors Handled

1. **User Not Found** - User doesn't exist in UserAuthService
2. **Product Not Found** - Product doesn't exist in ProductCategoryService
3. **Insufficient Stock** - Product quantity insufficient for order

Lines with validation errors are marked with status `VALIDATION_FAILED` and can be reviewed before order creation.

---

## Order Creation Details

- **One Order Per User** - All validated lines for a user create one order
- **Line Items** - Each validated line becomes a line item in the order
- **Order Total** - Automatically calculated as sum of line item subtotals
- **Status** - Order created with status `CONFIRMED`
- **Timestamps** - Order creation timestamps are tracked

---

## Monitoring Batch Progress

### Check Batch Status

Query the database to see current batch status:

```sql
SELECT 
  batch_id,
  file_name,
  batch_status,
  total_rows,
  success_rows,
  failed_rows,
  created_at
FROM bulk_order_batch
WHERE batch_id = 'BATCH-ABC123DEF456';
```

### Check Line Status

```sql
SELECT 
  id,
  batch_id,
  user_id,
  product_id,
  quantity,
  line_status,
  error_message,
  order_id,
  created_at
FROM bulk_order_line
WHERE batch_id = 'BATCH-ABC123DEF456'
ORDER BY line_status;
```

---

## Error Recovery

If validation fails for some lines:
1. Review the validation results
2. Fix the underlying issues (user/product doesn't exist, insufficient stock)
3. Re-run validation - will revalidate all PENDING lines

If order creation fails:
1. Check the order creation results
2. Fix the issue (ensure all products are fetchable)
3. Re-run order creation - will create orders for all VALIDATED lines

---

## Configuration

Ensure these properties are set in `application.properties`:

```properties
# Service URLs
userauth.url=http://localhost:8091
productcategory.url=http://localhost:8092
```

---

## Integration Points

### UserAuthService
- **Endpoint:** `GET /v1/user/{userId}`
- **Used in:** Validation phase
- **Purpose:** Verify user exists

### ProductCategoryService
- **Endpoint:** `GET /v1/product/{productId}`
- **Used in:** Validation phase (check existence and stock)
- **Used in:** Order creation phase (fetch price for calculations)
- **Purpose:** Verify product exists, check stock, get pricing

---

## Performance Considerations

- **Batch Size:** System can handle thousands of lines per batch
- **Validation Phase:** Parallelizable (each line is independent)
- **Order Creation Phase:** Groups by user to minimize database inserts
- **External Calls:** RestTemplate calls are sequential (can be optimized with async)

---

## Next Steps (Future Enhancements)

1. **Async Processing** - Use @Async to process lines in parallel
2. **Scheduled Tasks** - Automatically trigger validation/order creation
3. **Retry Logic** - Implement retry with exponential backoff
4. **Email Notifications** - Notify admins of batch completion
5. **Webhook Callbacks** - Notify external systems of batch status
6. **Metrics** - Track success/failure rates per batch

---

## Testing

### Manual Testing Checklist

- [ ] Upload a bulk order file
- [ ] Validate the batch
- [ ] Verify validation results show correct success/failure counts
- [ ] Fix any issues (add missing users/products)
- [ ] Run validation again
- [ ] Create orders from validated lines
- [ ] Verify orders were created in database
- [ ] Check order totals are calculated correctly
- [ ] Verify line items are associated with orders

### Test Scenarios

1. **All Valid Lines** - All lines pass validation and create orders
2. **Some Invalid Lines** - Some lines fail validation, others create orders
3. **All Invalid Lines** - All lines fail validation, no orders created
4. **Missing User** - Line fails because user doesn't exist
5. **Missing Product** - Line fails because product doesn't exist
6. **Insufficient Stock** - Line fails because product quantity is too low

---

## Support

For issues or questions:
1. Check the validation/order creation results for error messages
2. Review the logs in the console
3. Check the database for batch/line statuses
4. Verify external service URLs are correct and services are running

