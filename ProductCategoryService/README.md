# ProductCategoryService

## Overview
ProductCategoryService is a microservice responsible for maintaining the e-commerce product catalog and categories. It manages inventory stock levels, provides paginated catalog retrieval, and exports stock update endpoints (`reduce` and `restore` quantity API) called by downstream ordering services.

## Tech Stack
- **Java 17**
- **Spring Boot 4.1.0** (Web MVC, Cache, Validation)
- **Spring Data JPA** + **Hibernate**
- **Caffeine Cache** (configured local, in-memory cache)
- **MySQL 8.0**
- **Spring Security Crypto**
- **Springdoc OpenAPI v2.8.9** (Swagger UI documentation)
- **Maven** build system

## Architecture & Key Design Decisions
- **In-Memory Query Optimization**: Catalog details are cached locally using Caffeine Cache via standard Spring annotations (`@Cacheable`, `@CachePut`, `@CacheEvict`). The cache is configured with a maximum size of 1,000 elements and a write-based TTL of 10 minutes.
- **Cache-Property Discrepancy Note**: The configuration class is named `RedisCacheConfig` and a Redis dependency is present, but the active bean configures Caffeine Cache (`CaffeineCacheManager`). Redis properties are defined but Caffeine manages the product cache locally in memory.
- **Dynamic Category Allocation**: During product creation (`POST /v1/product`), if the category does not exist, the service dynamically initializes and saves it. If the product name matches an existing `INACTIVE` item, the service reactivates the record and accumulates the stock.
- **Isolated Inventory Controls**: Includes specialized PATCH APIs to reduce and restore quantity. Concurrency is handled by JPA operations under transactions. Note that quantity is stored as a standard primitive `int`, and the service does not enforce a floor check in Java, making validation in calling systems (like OrderService) critical.

## API Endpoints
All endpoints are prefixed with `/v1/product` or `/v1/category`.

### Product Operations (`/v1/product`)
| Method | Path | Description | Auth Required |
|:---|:---|:---|:---|
| `POST` | `/v1/product` | Creates a new product and handles dynamic category mapping | No |
| `GET` | `/v1/product` | Retrieves all active products (non-paginated) | No |
| `GET` | `/v1/product/page` | Retrieves products paginated; supports `page`, `size`, `sort` query parameters | No |
| `GET` | `/v1/product/{id}` | Retrieves a product by ID; caches response (`@Cacheable`) | No |
| `PUT` | `/v1/product/{id}` | Updates product fields; refreshes cache (`@CachePut`) | No |
| `DELETE` | `/v1/product/{id}` | Soft-deletes a product; evicts cache (`@CacheEvict`) | No |
| `PATCH` | `/v1/product/{id}/restore` | Restores inventory (adds stock); evicts cache (`@CacheEvict`) | No |
| `PATCH` | `/v1/product/{id}/reduce` | Reduces inventory (removes stock); evicts cache (`@CacheEvict`) | No |

### Category Operations (`/v1/category`)
| Method | Path | Description | Auth Required |
|:---|:---|:---|:---|
| `POST` | `/v1/category` | Creates a new category | No |
| `GET` | `/v1/category` | Retrieves all active categories (non-paginated) | No |
| `GET` | `/v1/category/page` | Retrieves categories paginated | No |
| `GET` | `/v1/category/{id}` | Retrieves category by ID | No |
| `PUT` | `/v1/category/{id}` | Updates category details | No |
| `DELETE` | `/v1/category/{id}` | Soft-deletes a category | No |
| `DELETE` | `/v1/category/{id}/permanent` | Permanently deletes category from database | No |

## Data Model

```mermaid
erDiagram
    Category ||--o{ Product : classifies
    Category {
        Long id PK
        String name
        String description
        State state
        LocalDateTime createdAt
        LocalDateTime updatedAt
    }
    Product {
        Long id PK
        String name
        String description
        BigDecimal price
        String imageUrl
        int quantity
        Long category_id FK
        State state
        LocalDateTime createdAt
        LocalDateTime updatedAt
    }
```

- **Category**: Tracks category naming and links to a list of classification products (lazily loaded).
- **Product**: Holds basic catalog fields, pricing, inventory quantity, and maintains a foreign key join column (`category_id`) back to Category.

## Setup & Run Instructions

### Prerequisites
- JDK 17
- Maven 3.9+
- MySQL 8.0 running locally on port 3306 or 3307

### Environment Variables
Configure the following:
- `SERVER_PORT`: Port to run the service (defaults to `8092`)
- `SPRING_DATASOURCE_URL`: JDBC connection URL (e.g., `jdbc:mysql://localhost:3307/productcategory_db`)
- `SPRING_DATASOURCE_USERNAME`: MySQL user
- `SPRING_DATASOURCE_PASSWORD`: MySQL password

### Build and Run
Build the executable JAR:
```bash
mvn clean package
```

Run the application:
```bash
mvn spring-boot:run
```
The service will start on port `8092`. The Swagger UI is accessible at `http://localhost:8092/swagger-ui.html`.

## Testing
The service contains JUnit tests verifying context load setup.

Run the test suite:
```bash
mvn test
```

## Folder Structure
```
ProductCategoryService/
├── pom.xml                                 # Maven dependencies and plugin builds
├── Dockerfile                              # Multi-stage Docker build config
└── src/
    ├── main/
    │   ├── java/com/example/productCategoryService/
    │   │   ├── Configuration/
    │   │   │   └── RedisCacheConfig.java   # Configures CaffeineCacheManager
    │   │   ├── Controller/
    │   │   │   ├── CategoryController.java # Category REST endpoints
    │   │   │   ├── GlobalExceptionController.java # Exception mapping advice
    │   │   │   └── ProductController.java  # Product catalog and stock REST endpoints
    │   │   ├── DTO/
    │   │   │   ├── CategoryRequestDTO.java
    │   │   │   ├── CategoryResponseDTO.java
    │   │   │   ├── ProductRequestDTO.java
    │   │   │   └── ProductResponseDTO.java
    │   │   ├── Exception/
    │   │   │   ├── DuplicateProductException.java
    │   │   │   └── ProductNotFoundException.java
    │   │   ├── Model/
    │   │   │   ├── BaseModel.java          # Mapped audit superclass
    │   │   │   ├── Category.java           # Category entity mappings
    │   │   │   ├── Product.java            # Product entity mappings
    │   │   │   └── State.java              # State enum (ACTIVE/INACTIVE)
    │   │   ├── Repository/
    │   │   │   ├── CategoryRepository.java
    │   │   │   └── ProductRepository.java
    │   │   ├── Service/
    │   │   │   ├── ICategoryService.java   # Category business contracts
    │   │   │   ├── IProductService.java    # Product business contracts
    │   │   │   ├── CategoryServiceImpl.java
    │   │   │   └── ProductServiceImpl.java # Product logic & cache orchestration
    │   │   └── ProductCategoryServiceApplication.java # Spring entry point
    │   └── resources/
    │       └── application.properties      # Defaults configurations
    └── test/
        └── java/com/example/productCategoryService/
            └── ProductCategoryServiceApplicationTests.java # Context loading verification
```
