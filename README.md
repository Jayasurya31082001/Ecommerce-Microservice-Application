# E-Commerce Microservices Platform

A Java-based e-commerce backend architecture built as three decoupled microservices, implementing database-per-service isolation, asynchronous spreadsheet-based bulk ordering, and in-memory catalog caching.

## Problem Statement
Standard monolithic e-commerce platforms suffer from tight catalog and ordering module coupling, leading to database lock contention, slow response times during inventory updates, and service-wide failures. This system addresses these issues by isolating core domains—User Identity, Product Catalog, and Transactions—into dedicated microservices with isolated databases, utilizing asynchronous bulk execution for intensive order pipelines.

## High-Level Architecture
The application uses a **Database-per-Service** pattern. Each microservice owns its schema and database instance. Communication between services occurs over HTTP/REST.

```mermaid
flowchart TD
    Client([Client]) -->|REST API / Headers| OS[OrderService :8093]
    OS -->|REST User validation| UAS[UserAuthService :8091]
    OS -->|REST Stock reduction / restoration| PCS[ProductCategoryService :8092]
    
    UAS --> UADB[(userauth-db :3309)]
    PCS --> PCDB[(productcategory-db :3307)]
    OS --> ODB[(order-db :3308)]
    PCS -.->|Configured locally| Redis[(redis :6379)]
```

### 1. Normal Order Workflow
The shopping cart actions synchronously reserve inventory items to prevent overbooking, allowing the final checkout phase to run with pre-allocated stock.

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant OS as OrderService (:8093)
    participant UAS as UserAuthService (:8091)
    participant PCS as ProductCategoryService (:8092)

    Note over Client, PCS: Phase A: Add Item to Cart (Synchronous Reservation)
    Client->>OS: POST /cart
    OS->>UAS: GET /v1/user/{id} (Validate User)
    UAS-->>OS: User Details
    OS->>PCS: GET /v1/product/{id} (Validate Product & Get Price)
    PCS-->>OS: Product Details
    OS->>PCS: PATCH /v1/product/{id}/reduce?qty={qty} (Reserve Stock)
    PCS-->>OS: Stock Reduced Response
    OS->>OS: Save CartItem (MySQL order_db)
    OS-->>Client: 201 Created

    Note over Client, PCS: Phase B: Checkout Cart (Convert to Order)
    Client->>OS: POST /order/placeOrder
    OS->>UAS: GET /v1/user/{id} (Validate User)
    UAS-->>OS: User Details
    OS->>OS: Convert CartItems to LineItems
    OS->>OS: Save Order & LineItems (MySQL order_db)
    OS->>OS: Clear Cart Items (MySQL order_db)
    OS-->>Client: 201 Created (Order Response)
```

### 2. Bulk Order Workflow (Asynchronous Ingestion)
The bulk order engine uploads, parses, validates, and creates transactions asynchronously to accommodate large spreadsheet operations.

```mermaid
flowchart TD
    Client([Client]) -->|1. POST /bulkorder/upload | OS[OrderService]
    OS -->|2. Excel Parser saves rows| ODB[(order-db)]
    OS -->>|3. Return batchId (Immediate response)| Client
    
    subgraph asyncExecutor [Asynchronous Thread Pool]
        ABS[AsyncBatchProcessingService] -->|4. Trigger Async Job| VBS[BulkValidationBatchService]
        VBS -->|5. Validate user existence| UAS[UserAuthService]
        VBS -->|6. Validate & reserve stock| PCS[ProductCategoryService]
        VBS -->|7. Update row status VALIDATED / FAILED| ODB
        
        ABS -->|8. Trigger Order Creation| CBS[BulkOrderCreationBatchService]
        CBS -->|9. Group rows by user & fetch prices| PCS
        CBS -->|10. Persist generated Orders| ODB
        CBS -->|11. Update status ORDER_CREATED / FAILED| ODB
    end
```

## Services Overview

| Service | Port | Database | Responsibility | Documentation |
|:---|:---|:---|:---|:---|
| **UserAuthService** | `8091` | `userauth_db` | Registration, profile updates, password encoding, soft deletions | [README](file:///C:/Users/user/eclipse-workspace/Ecomm-Backend/Ecommerce-Microservice-Application/UserAuthService/README.md) |
| **ProductCategoryService** | `8092` | `productcategory_db` | Inventory management, catalog queries, Caffeine-based caching | [README](file:///C:/Users/user/eclipse-workspace/Ecomm-Backend/Ecommerce-Microservice-Application/ProductCategoryService/README.md) |
| **OrderService** | `8093` | `order_db` | Shopping cart operations, checkout processing, Excel bulk imports | [README](file:///C:/Users/user/eclipse-workspace/Ecomm-Backend/Ecommerce-Microservice-Application/OrderService/README.md) |

## Key Engineering Highlights
- **Synchronized Cart Isolation**: Protects shopping cart quantities from local race conditions under concurrent requests using JVM-level synchronized monitors in `CartServiceImpl.addToCart`.
- **Asynchronous Bulk Processing Pipeline**: Implements spreadsheet-based bulk order imports using Apache POI. Ingested files are validated, saved, and processed on background thread pools using Spring's `@Async` annotation with a customized `ThreadPoolTaskExecutor` (5 core, 20 max threads, 100 queue capacity) to prevent request blocking.
- **REST Request Customization**: Configures `RestTemplate` using Apache `HttpClient 5` (`HttpComponentsClientHttpRequestFactory`) in OrderService, bypassing JDK HTTP client limitations to support `PATCH` verb operations.
- **Database-per-Service Isolation**: Enforces architectural boundaries by isolating database schemas in separate containers, running independently with distinct credentials.

## Tech Stack Summary
- **Languages & Frameworks**: Java 17, Spring Boot 4.1.0 (Spring Framework 7), Spring Data JPA
- **Databases & Cache**: MySQL 8.0, Caffeine local cache, Redis container
- **Integrations & Formats**: Apache POI 5.2.3, Apache HttpClient 5, Lombok
- **API Documentation**: Springdoc OpenAPI v2.8.9 (Swagger UI)
- **Containerization**: Docker, Docker Compose v2

## How to Run Locally

### Zero-Configuration Launch (Docker Compose)
Ensure Docker Desktop is running, then run the following in the repository root:
```bash
docker compose up --build
```
This command builds all service images, provisions three MySQL containers and one Redis container, runs database health checks, and boots the microservices.

### Endpoint Port Map
Once running, the services expose the following REST interfaces and Interactive Swagger documentation pages:

| Service | Base URL | Swagger UI Endpoint |
|:---|:---|:---|
| **UserAuthService** | `http://localhost:8091` | `http://localhost:8091/swagger-ui.html` |
| **ProductCategoryService** | `http://localhost:8092` | `http://localhost:8092/swagger-ui.html` |
| **OrderService** | `http://localhost:8093` | `http://localhost:8093/swagger-ui.html` |

### Database Connections (External Host Access)
For inspection using client tools like MySQL Workbench, connect using:
- **UserAuth Database**: Port `3309` (DB name: `userauth_db`, User: `root`, PW: `Welcome@123`)
- **Product Database**: Port `3307` (DB name: `productcategory_db`, User: `root`, PW: `Welcome@123`)
- **Order Database**: Port `3308` (DB name: `order_db`, User: `root`, PW: `Welcome@123`)
- **Redis Server**: Port `6379`

## Future Improvements
- **Distributed Locks**: Replace JVM-level Java `synchronized` cart methods with Redis-backed distributed locks (`Redisson`) to ensure consistency across multiple service nodes.
- **JWT Authentication**: Move from ID-validation headers to stateless JWT signature validation using Spring Security filter chains.
- **Transactional Consistency (Saga Pattern)**: Implement full two-phase commits or a transactional outbox saga orchestration for bulk order batch flows to restore inventory if database writes fail during order creation.
- **Redis Cache Integration**: Swap the local Caffeine cache instance in ProductCategoryService for a distributed Redis cache backend as intended by the project configuration.
