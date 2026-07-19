# OrderService

## Overview
OrderService is the core transactional service managing shopping carts, checkouts, order processing, and bulk order batch ingestion. It coordinates workflows across `UserAuthService` (identity validation) and `ProductCategoryService` (inventory stock checks and reservations).

## Tech Stack
- **Java 17**
- **Spring Boot 4.1.0** (Web MVC, Async Task, Validation)
- **Spring Data JPA** + **Hibernate**
- **Apache POI 5.2.3** (Excel file parsing and report writing)
- **Apache HttpClient 5** (backing `RestTemplate` request factories for PATCH APIs)
- **MySQL 8.0**
- **Maven** build system

## Architecture & Key Design Decisions
- **Stock Reservation Strategy**: Employs an optimistic stock reservation strategy during cart operations. When a user adds an item to the cart, OrderService calls ProductCategoryService to reduce inventory immediately. If the item is removed from the cart, stock is restored. Checkout converts the cart items into a permanent order and clears the cart.
- **Thread Safety**: The `addToCart` operation is declared `synchronized` to protect local in-memory cart states from race conditions during concurrent additions. Note that this works only on single-instance nodes.
- **Asynchronous Ingestion Pipeline**: Handles bulk orders uploaded via Excel spreadsheets. The files are parsed using Apache POI, and line items are saved to database tables. An asynchronous thread pool executor (`asyncExecutor` with 5 core, 20 max threads) validates items and generates orders on a background thread using Spring's `@Async` annotation.
- **Transaction & Stock Compensation Limitations**: In the bulk order pipeline, stock is reduced during validation. If a user's order creation fails subsequent to validation (e.g. database constraint error), the stock is not automatically restored. This represents a known architectural constraint in the batch orchestration flow.

## API Endpoints
All endpoints are prefixed with `/cart`, `/order`, or `/bulkorder`.

### Cart Operations (`/cart`)
*Expects the user identity in the `X-User-ID` request header.*

| Method | Path | Description | Auth Required |
|:---|:---|:---|:---|
| `POST` | `/cart` | Adds a product to the user's cart; reduces inventory | Yes (`X-User-ID`) |
| `DELETE` | `/cart/{productId}` | Removes a product from the cart; restores inventory | Yes (`X-User-ID`) |
| `GET` | `/cart` | Retrieves the user's active cart | Yes (`X-User-ID`) |
| `DELETE` | `/cart` | Clears the cart without restoring inventory (checkout cleanup) | Yes (`X-User-ID`) |

### Order Operations (`/order`)
*Expects the user identity in the `X-User-ID` request header.*

| Method | Path | Description | Auth Required |
|:---|:---|:---|:---|
| `POST` | `/order/placeOrder` | Places an order from the user's cart; clears the cart | Yes (`X-User-ID`) |
| `GET` | `/order/user/` | Retrieves all orders placed by the user | Yes (`X-User-ID`) |

### Bulk Order Operations (`/bulkorder`)
| Method | Path | Description | Auth Required |
|:---|:---|:---|:---|
| `GET` | `/bulkorder/Template` | Downloads the bulk order Excel import template | No |
| `POST` | `/bulkorder/upload` | Uploads a `.xlsx` bulk order spreadsheet and starts async processing | No |
| `GET` | `/bulkorder/batch/{batchId}` | Downloads processing reports (success/error flags) for a batch | No |
| `POST` | `/bulkorder/{batchId}/validate` | Triggers manual batch verification and stock reservation | No |
| `POST` | `/bulkorder/{batchId}/create-orders` | Triggers manual creation of orders from a validated batch | No |

## Data Model

```mermaid
erDiagram
    Order ||--o{ LineItem : contains
    BulkOrderBatch ||--o{ BulkOrderLine : tracks
    BulkOrderLine |o--o| Order : links
    Order {
        Long id PK
        String orderNumber
        Long userId
        BigDecimal totalAmount
        OrderStatus orderStatus
        LocalDateTime createdAt
        LocalDateTime updatedAt
    }
    LineItem {
        Long id PK
        Long order_id FK
        Long productId
        int quantity
        BigDecimal unitPrice
        BigDecimal subTotal
        LocalDateTime createdAt
        LocalDateTime updatedAt
    }
    CartItem {
        Long id PK
        Long userId
        Long productId
        int quantity
        BigDecimal totalPrice
        LocalDateTime createdAt
        LocalDateTime updatedAt
    }
    BulkOrderBatch {
        Long id PK
        String batchId
        String fileName
        Integer totalRows
        Integer successRows
        Integer failedRows
        BatchStatus batchStatus
        OffsetDateTime createdAt
    }
    BulkOrderLine {
        Long id PK
        String batchId
        Long userId
        Long productId
        Integer quantity
        LineStatus lineStatus
        Long order_id FK
        String errorMessage
        OffsetDateTime createdAt
    }
```

- **Order & LineItem**: Classic header-detail relational order maps. LineItems track product ID, locked unit price at transaction checkout, and subtotal.
- **CartItem**: Audited entities holding transient shopping basket records before checkout.
- **BulkOrderBatch & BulkOrderLine**: Model metadata records for tracking spreadsheet processing runs. If a line is processed successfully, it points directly to the resulting generated `Order`.

## Setup & Run Instructions

### Prerequisites
- JDK 17
- Maven 3.9+
- MySQL 8.0 running locally on port 3306 or 3308

### Environment Variables
- `SERVER_PORT`: Port to run the service (defaults to `8093`)
- `SPRING_DATASOURCE_URL`: JDBC connection URL (e.g., `jdbc:mysql://localhost:3308/order_db`)
- `SPRING_DATASOURCE_USERNAME`: MySQL user
- `SPRING_DATASOURCE_PASSWORD`: MySQL password
- `USERAUTH_URL`: Address of the UserAuthService (e.g., `http://localhost:8091`)
- `PRODUCTCATEGORY_URL`: Address of the ProductCategoryService (e.g., `http://localhost:8092`)

### Build and Run
Build the executable JAR:
```bash
mvn clean package
```

Run the application:
```bash
mvn spring-boot:run
```
The service will start on port `8093`. The Swagger UI is accessible at `http://localhost:8093/swagger-ui.html`.

## Testing
The service contains JUnit tests verifying context load setup.

Run the test suite:
```bash
mvn test
```

## Folder Structure
```
OrderService/
├── pom.xml                                 # Maven dependencies and POI configs
├── Dockerfile                              # Multi-stage Docker build config
└── src/
    ├── main/
    │   ├── java/com/example/orderservice/
    │   │   ├── Client/
    │   │   │   └── RestTemplateAPIClient.java # HTTP communication abstraction wrapper
    │   │   ├── Configuration/
    │   │   │   ├── AsyncConfiguration.java    # ThreadPoolTaskExecutor configuration
    │   │   │   └── RestTemplateConfig.java    # Configures Apache Http Client 5
    │   │   ├── Controller/
    │   │   │   ├── BulkOrderController.java   # Excel sheet upload/validation routes
    │   │   │   ├── CartController.java        # Shopping cart API endpoints
    │   │   │   └── OrderController.java       # Checkout and order histories
    │   │   ├── DTO/                           # Request/Response payloads
    │   │   ├── Exception/                     # Service error definitions
    │   │   ├── Model/
    │   │   │   ├── BaseModel.java             # Audited base entity template
    │   │   │   ├── BatchStatus.java           # Batch metadata statuses
    │   │   │   ├── BulkOrderBatch.java        # Bulk upload file metadata
    │   │   │   ├── BulkOrderLine.java         # Bulk spreadsheet line record
    │   │   │   ├── CartItem.java              # Shopping cart record
    │   │   │   ├── LineItem.java              # Order line item record
    │   │   │   ├── Order.java                 # Order record
    │   │   │   ├── OrderStatus.java           # Order states (CONFIRMED/PENDING)
    │   │   │   └── LineStatus.java            # Processing states for lines
    │   │   ├── Repository/                    # Repository interface declarations
    │   │   ├── Service/
    │   │   │   ├── Batch/
    │   │   │   │   ├── AsyncBatchProcessingService.java  # Orchestrates async batch loops
    │   │   │   │   ├── BulkOrderCreationBatchService.java # Concurrently saves user orders
    │   │   │   │   └── BulkValidationBatchService.java    # Validates spreadsheet rows
    │   │   │   ├── Component/
    │   │   │   │   ├── BulkOrderFileParser.java       # Parses Excel files using POI
    │   │   │   │   ├── BulkOrderReportGenerator.java  # Builds spreadsheets with run logs
    │   │   │   │   ├── BulkOrderTemplateGenerator.java# Builds standard upload templates
    │   │   │   │   ├── ExcelHelper.java               # Apache POI helper classes
    │   │   │   │   ├── ParsedFile.java
    │   │   │   │   └── ParsedRow.java
    │   │   │   ├── BulkOrderService.java
    │   │   │   ├── CartServiceImpl.java           # Synchronized cart services
    │   │   │   └── OrderServiceImpl.java          # Core checkout coordinator logic
    │   │   └── OrderServiceApplication.java   # Spring Boot entry point
    │   └── resources/
    │       └── application.properties      # Defaults port and service routing configurations
    └── test/
        └── java/com/example/orderservice/
            └── OrderServiceApplicationTests.java # Context loading verification
```
