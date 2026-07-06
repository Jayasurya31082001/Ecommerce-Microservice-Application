# Database Schema - Bulk Order Batch Processing

## Overview

This document describes the database schema for the bulk order batch processing system.

---

## Table: `bulk_order_batch`

Tracks each bulk order batch upload.

### Columns

| Column | Type | Constraint | Description |
|--------|------|-----------|-------------|
| `id` | BIGINT | PRIMARY KEY, AUTO_INCREMENT | Unique identifier |
| `batch_id` | VARCHAR(255) | NOT NULL, UNIQUE | Unique batch identifier |
| `file_name` | VARCHAR(255) | NOT NULL | Original filename |
| `total_rows` | INT | NOT NULL | Total rows in file |
| `success_rows` | INT | NOT NULL | Successfully processed rows |
| `failed_rows` | INT | NOT NULL | Failed rows |
| `batch_status` | VARCHAR(50) | NOT NULL | Current batch status |
| `created_at` | TIMESTAMP | NOT NULL | Creation timestamp |

### Batch Status Values

```
UPLOADED                    - File uploaded, waiting for validation
VALIDATION_IN_PROGRESS      - Currently running validation
VALIDATION_COMPLETED        - Validation phase completed
ORDER_CREATION_IN_PROGRESS  - Currently creating orders
ORDER_CREATION_COMPLETED    - Order creation phase completed
```

### Example Queries

```sql
-- Find batch by ID
SELECT * FROM bulk_order_batch WHERE batch_id = 'BATCH-ABC123DEF456';

-- Get all batches with status
SELECT batch_id, batch_status, total_rows, success_rows, failed_rows, created_at 
FROM bulk_order_batch 
ORDER BY created_at DESC;

-- Count batches by status
SELECT batch_status, COUNT(*) as count 
FROM bulk_order_batch 
GROUP BY batch_status;

-- Get recent batches
SELECT * FROM bulk_order_batch 
ORDER BY created_at DESC 
LIMIT 10;
```

---

## Table: `bulk_order_line`

Tracks individual line items in a bulk order batch.

### Columns

| Column | Type | Constraint | Description |
|--------|------|-----------|-------------|
| `id` | BIGINT | PRIMARY KEY, AUTO_INCREMENT | Unique identifier |
| `batch_id` | VARCHAR(255) | NOT NULL, FOREIGN KEY | Reference to batch |
| `user_id` | BIGINT | NOT NULL | User to place order |
| `product_id` | BIGINT | NOT NULL | Product to order |
| `quantity` | INT | NOT NULL | Quantity to order |
| `line_status` | VARCHAR(50) | NOT NULL | Current line status |
| `error_message` | TEXT | NULL | Validation/creation error |
| `order_id` | BIGINT | NULL, FOREIGN KEY | Reference to created order |
| `created_at` | TIMESTAMP | NOT NULL | Creation timestamp |

### Line Status Values

```
PENDING             - Initial status after file upload
VALIDATED           - Passed all validation checks
VALIDATION_FAILED   - Failed validation
ORDER_CREATED       - Order successfully created
ORDER_FAILED        - Failed to create order
```

### Indexes

```sql
-- For batch lookup
CREATE INDEX idx_bulk_order_line_batch_id ON bulk_order_line(batch_id);

-- For status queries
CREATE INDEX idx_bulk_order_line_status ON bulk_order_line(line_status);

-- For user/batch queries
CREATE INDEX idx_bulk_order_line_batch_user ON bulk_order_line(batch_id, user_id);

-- For order reference
CREATE INDEX idx_bulk_order_line_order_id ON bulk_order_line(order_id);
```

### Example Queries

```sql
-- Find all lines in batch
SELECT * FROM bulk_order_line WHERE batch_id = 'BATCH-ABC123DEF456';

-- Find lines by status
SELECT * FROM bulk_order_line 
WHERE batch_id = 'BATCH-ABC123DEF456' 
AND line_status = 'PENDING';

-- Find validated lines
SELECT * FROM bulk_order_line 
WHERE batch_id = 'BATCH-ABC123DEF456' 
AND line_status = 'VALIDATED';

-- Find failed validations
SELECT * FROM bulk_order_line 
WHERE batch_id = 'BATCH-ABC123DEF456' 
AND line_status = 'VALIDATION_FAILED';

-- Find lines for specific user
SELECT * FROM bulk_order_line 
WHERE batch_id = 'BATCH-ABC123DEF456' 
AND user_id = 101;

-- Count lines by status
SELECT line_status, COUNT(*) as count 
FROM bulk_order_line 
WHERE batch_id = 'BATCH-ABC123DEF456'
GROUP BY line_status;

-- Find lines with errors
SELECT id, batch_id, user_id, product_id, line_status, error_message 
FROM bulk_order_line 
WHERE error_message IS NOT NULL 
AND batch_id = 'BATCH-ABC123DEF456';
```

---

## Table: `orders`

Existing table, no schema changes needed. Lines reference this table via `order_id`.

### Relevant Columns

| Column | Type | Description |
|--------|------|-------------|
| `id` | BIGINT | Order ID (referenced by bulk_order_line) |
| `user_id` | BIGINT | User who placed order |
| `total_amount` | DECIMAL(19,2) | Total order amount |
| `order_status` | VARCHAR(50) | CONFIRMED for bulk orders |
| `created_at` | TIMESTAMP | Creation timestamp |

---

## Table: `line_items`

Existing table, no schema changes needed.

### Relevant Columns

| Column | Type | Description |
|--------|------|-------------|
| `id` | BIGINT | Line item ID |
| `order_id` | BIGINT | Reference to order |
| `product_id` | BIGINT | Product in order |
| `quantity` | INT | Quantity ordered |
| `unit_price` | DECIMAL(19,2) | Price per unit |
| `sub_total` | DECIMAL(19,2) | Quantity × Unit Price |

---

## Data Flow

```
bulk_order_batch (UPLOADED)
    ↓
    → validate → bulk_order_line (PENDING → VALIDATED/VALIDATION_FAILED)
    ↓
bulk_order_batch (VALIDATION_COMPLETED)
    ↓
    → create orders → bulk_order_line (VALIDATED → ORDER_CREATED/ORDER_FAILED)
    ↓
bulk_order_batch (ORDER_CREATION_COMPLETED)
    ↓
    → orders / line_items (created)
```

---

## Stored Procedures (Optional)

### Get Batch Summary

```sql
DELIMITER //

CREATE PROCEDURE GetBatchSummary(IN p_batch_id VARCHAR(255))
BEGIN
    SELECT 
        b.batch_id,
        b.file_name,
        b.batch_status,
        b.total_rows,
        b.success_rows,
        b.failed_rows,
        b.created_at,
        COUNT(CASE WHEN l.line_status = 'PENDING' THEN 1 END) as pending_lines,
        COUNT(CASE WHEN l.line_status = 'VALIDATED' THEN 1 END) as validated_lines,
        COUNT(CASE WHEN l.line_status = 'VALIDATION_FAILED' THEN 1 END) as validation_failed_lines,
        COUNT(CASE WHEN l.line_status = 'ORDER_CREATED' THEN 1 END) as order_created_lines,
        COUNT(CASE WHEN l.line_status = 'ORDER_FAILED' THEN 1 END) as order_failed_lines
    FROM bulk_order_batch b
    LEFT JOIN bulk_order_line l ON b.batch_id = l.batch_id
    WHERE b.batch_id = p_batch_id
    GROUP BY b.id;
END //

DELIMITER ;

-- Usage:
CALL GetBatchSummary('BATCH-ABC123DEF456');
```

### Get Batch Processing Statistics

```sql
DELIMITER //

CREATE PROCEDURE GetBatchStats()
BEGIN
    SELECT 
        batch_status,
        COUNT(*) as batch_count,
        SUM(total_rows) as total_lines,
        SUM(success_rows) as successful_lines,
        SUM(failed_rows) as failed_lines
    FROM bulk_order_batch
    GROUP BY batch_status
    ORDER BY batch_status;
END //

DELIMITER ;

-- Usage:
CALL GetBatchStats();
```

---

## Views (Optional)

### Batch Processing Status

```sql
CREATE VIEW v_batch_processing_status AS
SELECT 
    b.batch_id,
    b.file_name,
    b.batch_status,
    b.total_rows,
    b.success_rows,
    b.failed_rows,
    ROUND((b.success_rows * 100.0) / b.total_rows, 2) as success_rate,
    COUNT(DISTINCT CASE WHEN l.line_status = 'ORDER_CREATED' THEN l.id END) as orders_created,
    b.created_at
FROM bulk_order_batch b
LEFT JOIN bulk_order_line l ON b.batch_id = l.batch_id
GROUP BY b.id
ORDER BY b.created_at DESC;

-- Usage:
SELECT * FROM v_batch_processing_status;
```

### Line Item Errors

```sql
CREATE VIEW v_line_item_errors AS
SELECT 
    l.id as line_id,
    l.batch_id,
    l.user_id,
    l.product_id,
    l.quantity,
    l.line_status,
    l.error_message,
    b.file_name,
    b.created_at as batch_created_at
FROM bulk_order_line l
JOIN bulk_order_batch b ON l.batch_id = b.batch_id
WHERE l.line_status IN ('VALIDATION_FAILED', 'ORDER_FAILED')
ORDER BY l.created_at DESC;

-- Usage:
SELECT * FROM v_line_item_errors WHERE batch_id = 'BATCH-ABC123DEF456';
```

---

## Migration Script

For existing databases, run this to update status columns:

```sql
-- Add new status values to bulk_order_batch
UPDATE bulk_order_batch SET batch_status = 'UPLOADED' WHERE batch_status = 'UPLOADED';

-- Update bulk_order_line statuses
UPDATE bulk_order_line SET line_status = 'PENDING' WHERE line_status = 'PENDING';

-- Ensure batch_status column allows new values
ALTER TABLE bulk_order_batch 
MODIFY COLUMN batch_status VARCHAR(50) NOT NULL;

-- Ensure line_status column allows new values
ALTER TABLE bulk_order_line 
MODIFY COLUMN line_status VARCHAR(50) NOT NULL;

-- Add indexes for performance
CREATE INDEX idx_bulk_order_batch_status ON bulk_order_batch(batch_status);
CREATE INDEX idx_bulk_order_line_batch_status ON bulk_order_line(batch_id, line_status);
CREATE INDEX idx_bulk_order_line_created ON bulk_order_line(created_at);
```

---

## Backup Strategy

Before running batch processing on production:

```sql
-- Backup current state
CREATE TABLE bulk_order_batch_backup AS SELECT * FROM bulk_order_batch;
CREATE TABLE bulk_order_line_backup AS SELECT * FROM bulk_order_line;

-- After batch processing, verify data:
SELECT 
    batch_id,
    (SELECT COUNT(*) FROM bulk_order_line WHERE batch_id = b.batch_id) as line_count,
    (SELECT COUNT(DISTINCT order_id) FROM bulk_order_line WHERE batch_id = b.batch_id AND order_id IS NOT NULL) as orders_created
FROM bulk_order_batch b
WHERE batch_id = 'BATCH-ABC123DEF456';
```

---

## Monitoring Queries

### Batch Processing Progress

```sql
SELECT 
    b.batch_id,
    b.batch_status,
    ROUND((b.success_rows * 100.0) / b.total_rows, 1) as success_rate,
    SUM(CASE WHEN l.line_status = 'PENDING' THEN 1 ELSE 0 END) as pending,
    SUM(CASE WHEN l.line_status = 'VALIDATED' THEN 1 ELSE 0 END) as validated,
    SUM(CASE WHEN l.line_status = 'VALIDATION_FAILED' THEN 1 ELSE 0 END) as validation_failed,
    SUM(CASE WHEN l.line_status = 'ORDER_CREATED' THEN 1 ELSE 0 END) as orders_created,
    SUM(CASE WHEN l.line_status = 'ORDER_FAILED' THEN 1 ELSE 0 END) as order_failed
FROM bulk_order_batch b
LEFT JOIN bulk_order_line l ON b.batch_id = l.batch_id
GROUP BY b.batch_id
ORDER BY b.created_at DESC;
```

### Error Distribution

```sql
SELECT 
    line_status,
    COUNT(*) as count,
    ROUND((COUNT(*) * 100.0) / (SELECT COUNT(*) FROM bulk_order_line), 2) as percentage
FROM bulk_order_line
GROUP BY line_status
ORDER BY count DESC;
```

---

## Performance Tuning

### Identify Slow Queries

```sql
-- Lines taking long to process
SELECT 
    id,
    batch_id,
    user_id,
    product_id,
    TIMEDIFF(NOW(), created_at) as age
FROM bulk_order_line
WHERE line_status = 'PENDING'
ORDER BY created_at ASC;

-- Batches stuck in processing
SELECT * FROM bulk_order_batch 
WHERE batch_status IN ('VALIDATION_IN_PROGRESS', 'ORDER_CREATION_IN_PROGRESS')
AND created_at < DATE_SUB(NOW(), INTERVAL 1 HOUR);
```

### Query Optimization

```sql
-- Analyze table for better query planning
ANALYZE TABLE bulk_order_batch;
ANALYZE TABLE bulk_order_line;

-- Check table statistics
SHOW TABLE STATUS WHERE Name IN ('bulk_order_batch', 'bulk_order_line');
```

---

## Summary

The bulk order batch processing system uses two main tables:
- **bulk_order_batch** - Tracks batch uploads and overall status
- **bulk_order_line** - Tracks individual line items and their processing status

Lines progress through statuses (PENDING → VALIDATED → ORDER_CREATED) as they're processed through the two phases.

The system is designed for:
- ✅ High concurrency (multiple batches processing simultaneously)
- ✅ Efficient querying (proper indexes on common queries)
- ✅ Easy monitoring (clear status tracking)
- ✅ Audit trail (timestamps and status history)

