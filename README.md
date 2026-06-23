# EComm Microservices

A backend e-commerce system built as three independent Spring Boot microservices, each with its own MySQL database, orchestrated locally with Docker Compose.

The system follows a **database-per-service** architecture: every service owns its data and communicates with the others over HTTP.

---

## Architecture

| Service | Port | Database | Responsibility |
|------------------------|------|----------------------|------------------------------------------------------|
| **UserAuthService** | 8091 | `userauth_db` | User registration, authentication, and validation |
| **ProductCategoryService** | 8092 | `productcategory_db` | Products, categories, and stock/inventory management |
| **OrderService** | 8093 | `order_db` | Cart, orders, and checkout; orchestrates the order workflow |

### Order workflow

Ordering is a two-step process — items go into a **cart** first, then **checkout** turns the cart into an order:

1. **Add to cart** — the client adds products to a user's cart (managed by OrderService). OrderService verifies the product exists via **ProductCategoryService**. Stock is **not** changed at this stage; the cart only records intent.
2. **Checkout** — OrderService converts the cart into an order: it validates the user against **UserAuthService**, reduces stock for each item in **ProductCategoryService**, and creates the order. If a step fails, it compensates by restoring the stock (a simple saga-style flow). The cart is cleared once the order is placed.

```mermaid
flowchart LR
    Client([Client]) -->|1. add to cart| OS[OrderService :8093]
    Client -->|2. checkout| OS
    OS -->|verify product / reduce-restore stock| PCS[ProductCategoryService :8092]
    OS -->|validate user| UAS[UserAuthService :8091]
    UAS --> UADB[(userauth_db)]
    PCS --> PCDB[(productcategory_db)]
    OS --> ODB[(order_db)]
```

---

## Tech Stack

- **Java 25**
- **Spring Boot 4.1** (Spring Framework 7) — Web MVC, Data JPA
- **Hibernate** ORM + **MySQL 8**
- **Lombok** for boilerplate reduction
- **RestTemplate** (backed by Apache HttpClient 5) for inter-service calls
- **SpringDoc OpenAPI** (Swagger UI) for API documentation
- **Maven** build, **Docker** + **Docker Compose** for orchestration

---

## Prerequisites

To run the full stack you only need:

- **Docker Desktop** (with Docker Compose v2)

To run a service directly on your machine (without Docker):

- **JDK 25**
- **Maven 3.9+**
- **MySQL 8** running locally

---

## Getting Started

Clone the repository and bring the whole stack up:

```bash
git clone <your-repo-url>
cd "EComm microservice"
docker compose up --build
```

This builds all three service images, starts a MySQL container per service, waits for each database to be healthy, then starts the services.

Once running:

| Service | Base URL | Swagger UI |
|------------------------|--------------------------|-------------------------------------------|
| UserAuthService | http://localhost:8091 | http://localhost:8091/swagger-ui.html |
| ProductCategoryService | http://localhost:8092 | http://localhost:8092/swagger-ui.html |
| OrderService | http://localhost:8093 | http://localhost:8093/swagger-ui.html |

To stop everything:

```bash
docker compose down
```

Add `-v` to also remove the database volumes (wipes all data):

```bash
docker compose down -v
```

---

## Configuration

The services read their configuration from environment variables, which override `application.properties`. These are set in `docker-compose.yml`, so the same build runs unchanged both locally and in containers.

| Variable | Purpose | Example |
|------------------------------|---------------------------------------|------------------------------------------------|
| `SERVER_PORT` | Port the service listens on | `8093` |
| `SPRING_DATASOURCE_URL` | JDBC URL (uses the DB container name) | `jdbc:mysql://order-db:3306/order_db` |
| `SPRING_DATASOURCE_USERNAME` | Database user | `root` |
| `SPRING_DATASOURCE_PASSWORD` | Database password | `root` |
| `USERAUTH_URL` | OrderService → UserAuthService base URL | `http://userauthservice:8091` |
| `PRODUCTCATEGORY_URL` | OrderService → ProductCategoryService base URL | `http://productcategoryservice:8092` |

> **Inter-service URLs use Docker service names, not `localhost`.** Inside the Docker network a container's `localhost` refers to itself, so services address each other by their compose service name.

The default credentials (`root`/`root`) are for **local development only**. Use a `.env` file or a secrets manager before deploying anywhere real.

---

## Project Structure

```
EComm microservice/
├── docker-compose.yml
├── README.md
├── UserAuthService/
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/
├── ProductCategoryService/
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/
└── OrderService/
    ├── Dockerfile
    ├── pom.xml
    └── src/
```

Each service is a standalone Spring Boot project with its own `pom.xml`, `Dockerfile`, and source tree.

---

## API Overview

Full, interactive documentation is available via Swagger UI for each service (links above). A few example endpoints:

- `POST /users` — register a user (UserAuthService)
- `GET /users/{id}` — fetch / validate a user (UserAuthService)
- `GET /products` — list products (ProductCategoryService)
- `PATCH /v1/product/{id}/reduce?qty={qty}` — reduce stock (ProductCategoryService)
- `PATCH /v1/product/{id}/restore?qty={qty}` — restore stock, used for compensation (ProductCategoryService)
- `POST /cart/items` — add a product to the user's cart (OrderService)
- `GET /cart/{userId}` — view the user's cart (OrderService)
- `DELETE /cart/items/{id}` — remove an item from the cart (OrderService)
- `POST /orders` — checkout: convert the cart into an order (OrderService)

---

## Troubleshooting

Issues commonly hit while setting this project up:

**Build fails with `cannot find symbol` on Lombok getters/setters**
JDK 23+ disables annotation processing by default. Each service's `pom.xml` must enable it in the `maven-compiler-plugin`:
```xml
<configuration>
    <proc>full</proc>
    <annotationProcessorPaths>
        <path>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <version>1.18.46</version>
        </path>
    </annotationProcessorPaths>
</configuration>
```
This must be present in **all three** poms — the Docker build trusts only the pom, not your IDE settings.

**`Invalid HTTP method: PATCH`**
The default `RestTemplate` uses the JDK HTTP client, which doesn't support PATCH. Add the `httpclient5` dependency and back `RestTemplate` with `HttpComponentsClientHttpRequestFactory`.

**`bind: 0.0.0.0:3306 ... only one usage of each socket address`**
A local MySQL is already using host port 3306. Either change the DB's host-side port mapping in `docker-compose.yml` (e.g. `"3309:3306"`), remove the DB `ports:` mappings entirely, or stop your local MySQL.

**`Dockerfile: no such file or directory` during build**
Each service folder must contain a file named exactly `Dockerfile` (no extension). On Windows, watch for editors silently saving it as `Dockerfile.txt`.

---

## License

Specify a license here (e.g. MIT) if you intend to share this publicly.
