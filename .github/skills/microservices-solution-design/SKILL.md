---
name: microservices-solution-design
description: 'Designs microservice boundaries, ownership, contract-first OpenAPI 3.x REST APIs, versioning strategy, MySQL 8 schema-per-service data modeling,
 Spring Application Events-based event flows with @TransactionalEventListener, and Spring Cache strategy with ConcurrentHashMap. Produces ADRs and C4 component diagrams.
 Use this skill when planning a new microservice, defining API contracts, designing inter-service events, establishing data ownership, or documenting architectural decisions.
 Triggers: API design, microservice boundaries, service contract, OpenAPI spec, event-driven architecture, Spring events, database schema design, caching strategy, ADR.'
---

# Microservices Solution Design — Skill

## When to use / when NOT to use

**Use this skill when:**
- You are defining the scope and ownership of a new microservice.
- You need to design REST API contracts (request/response shapes, status codes, error handling).
- You are planning inter-service communication via Spring Application Events (event publishing, ordering, failure handling).
- You need to model data across services using schema-per-service approach in MySQL 8.
- You are designing a caching strategy using Spring Cache + ConcurrentHashMap.
- You need to document architectural decisions in an ADR.
- You are designing the C4 component or system context for this feature.

**Do NOT use this skill for:**
- Detailed implementation code (use `spring-boot-implementation`).
- Writing test code or test strategy (use `test-automation`).
- Deployment infrastructure (use `deployment-cicd`).

## Required inputs

Before you begin, have ready:
1. **User stories and acceptance criteria** (from requirements-engineering phase).
2. **Non-functional requirements** (performance, security, observability, data retention).
3. **List of stakeholders** (engineering leads, platform, security, DBA).
4. **Existing system context** (what services exist? What is their ownership?).
5. **Known constraints** (timeline, budget, team size, skill set).

If the requirement is unclear, ask clarifying questions before proceeding.

## Step-by-step procedure

### 1. Define service boundaries and ownership
Decide: Should this be a new microservice or feature in an existing service?

**Criteria for a new service:**
- Distinct business capability (domain-driven design bounded context).
- Independent scaling or deployment requirements.
- Separate team ownership.
- Different data model or access patterns.
- No shared mutable state with other services.

**Bad:** "Create a UserAuthService" (vague, unclear domain).

**Good:**
```
Service: UserAuthService
Domain: User authentication and authorization
Ownership: Platform Security team
Responsibilities:
  - User registration, login, logout
  - JWT token generation and validation
  - Role-based access control (RBAC)
  - OAuth 2.0 integration
Scale: 100-500 concurrent users per instance
Data: User credentials, JWT blacklist, session metadata
```

### 2. Design contract-first REST APIs using OpenAPI 3.x
Start with the API contract (request/response shapes) before writing code. Include:
- HTTP method and path (e.g., `POST /api/v1/users/login`).
- Request body (JSON schema).
- Response body (including correlation ID, timestamp, error details).
- Status codes (200, 201, 400, 401, 403, 500, etc.).
- Authentication and authorization.

See [templates/openapi-skeleton.yaml](./templates/openapi-skeleton.yaml) for a template.

**Bad:**
```yaml
paths:
  /login:
    post:
      summary: Login user
      parameters:
        - username
        - password
      responses:
        200: OK
```

**Good:**
```yaml
paths:
  /api/v1/users/login:
    post:
      summary: Authenticate user and return JWT token
      operationId: loginUser
      tags:
        - Authentication
      requestBody:
        required: true
        content:
          application/json:
            schema:
              type: object
              required: [email, password]
              properties:
                email:
                  type: string
                  format: email
                password:
                  type: string
                  format: password
                  minLength: 8
      responses:
        200:
          description: Authentication successful
          content:
            application/json:
              schema:
                type: object
                properties:
                  status:
                    type: integer
                    example: 200
                  data:
                    type: object
                    properties:
                      token:
                        type: string
                        description: JWT token (valid for 24 hours)
                      userId:
                        type: string
                      expiresAt:
                        type: string
                        format: date-time
                  correlationId:
                    type: string
                    format: uuid
        400:
          description: Invalid credentials or validation error
          content:
            application/problem+json:
              schema:
                $ref: '#/components/schemas/ProblemDetail'
        401:
          description: Unauthorized
        500:
          description: Internal server error
          content:
            application/problem+json:
              schema:
                $ref: '#/components/schemas/ProblemDetail'
      security: []  # No auth required for login
```

### 3. Define API versioning strategy
Always version your APIs. Use URL versioning (e.g., `/api/v1/`, `/api/v2/`) for clarity.

**Policy:**
- `/api/v1/` is the current stable version.
- `/api/v2/` is available if breaking changes are needed.
- Deprecation: announce 6 months before removal; log warnings.

### 4. Design event-driven communication using Spring Application Events
For inter-service communication within the same JVM (in-process) or across services (async publish-subscribe):

**In-process events (same JVM):**
Use Spring Application Events + `@TransactionalEventListener` for guaranteed ordering and cleanup.

**Example event design:**
```java
// Event class (immutable, serializable)
public record OrderCreatedEvent(
    String orderId,
    String customerId,
    List<OrderItem> items,
    BigDecimal totalPrice,
    LocalDateTime createdAt,
    String correlationId
) implements ApplicationEvent {
    @Override
    public Object getSource() {
        return this;
    }
}

// Publisher (in OrderService)
@Service
public class OrderService {
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public OrderResponse createOrder(CreateOrderRequest req) {
        // 1. Persist order to DB
        Order order = orderRepository.save(new Order(...));

        // 2. Publish event (only if transaction commits)
        eventPublisher.publishEvent(new OrderCreatedEvent(
            order.getId(),
            order.getCustomerId(),
            order.getItems(),
            order.getTotal(),
            LocalDateTime.now(),
            MDC.get("correlationId")
        ));

        return OrderResponse.from(order);
    }
}

        ### Assess distributed system trade-offs (CAP / PACELC)

        When designing inter-service communication, replication, caching, or any cross-service data flows you must always explicitly surface and document the distributed-systems tradeoffs. Ask these tradeoff questions early and record the decision in the ADR.

        Key concepts to apply:
        - CAP theorem: in the presence of a network Partition (P) you must choose between Consistency (C) and Availability (A).
        - PACELC: extends CAP — if there is a Partition (P) choose Availability vs Consistency; Else (E) (no partition) choose between Latency (L) and Consistency (C).

        Questions to ask (short checklist):
        - Is strong consistency required for this data/operation (e.g., payments, inventory reservations)? If yes, prefer CP behaviour and document impact on availability/latency.
        - Is high availability and low latency more important than strict consistency (e.g., product catalogue, read-heavy caches)? If yes, prefer AP behaviour and plan for eventual consistency and reconciliation.
        - How common/likely are network partitions in the deployment topology (multi-region, cloud provider outages)?
        - What is the acceptable staleness window for eventual consistency (seconds, minutes, hours)?
        - For caches: what is the acceptable tradeoff between serving stale reads vs extra latency from cache-miss/validation?
        - For writes replicated across regions: will you use synchronous replication (higher latency) or async replication (eventual consistency)?

        Practical guidance:
        - Document the chosen tradeoff (CP / AP / PACELC decision) in the ADR alongside rationale and consequences.
        - Map each API/event to the chosen consistency class. For example, mark order-confirmation and payment operations as "strongly consistent" and catalog reads as "available/low-latency, eventual consistency".
        - For event listeners and retry logic, prefer designs that tolerate eventual consistency (idempotency, reconciliation jobs, compensating actions) when AP decisions are taken.
        - Use bounded contexts and schema-per-service to limit blast radius of consistency decisions.
        - If strict consistency is required but multi-region latency is unacceptable, consider architectural alternatives (single-writer per shard/region, leader-election, or delegating to a consistency service).

        Examples:
        - Orders/Payments: typically favour consistency (CP) for monetary operations. Use transactional boundaries and synchronous confirmation flows where necessary.
        - Catalog/Search: typically favour availability/low-latency (AP) with eventual consistency; use background replication and cache-invalidation strategies.

        Always ask and record these tradeoffs whenever a distributed design choice is being made.


// Listener (in InventoryService, same JVM or async)
@Service
public class InventoryEventListener {
    private final InventoryService inventoryService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderCreated(OrderCreatedEvent event) {
        // This runs AFTER the OrderService transaction commits
        // Reserve inventory for the order
        inventoryService.reserveInventory(
            event.orderId(),
            event.items(),
            event.correlationId()
        );
    }

    @EventListener
    public void logOrderCreated(OrderCreatedEvent event) {
        log.info("Order created: orderId={}, customerId={}, correlationId={}",
            event.orderId(), event.customerId(), event.correlationId());
    }
}
```

**Event naming convention:**
- `<EntityName>CreatedEvent`, `<EntityName>UpdatedEvent`, `<EntityName>DeletedEvent`.
- Always include a correlation ID for distributed tracing.

**Failure handling:**
- If a listener throws an exception, other listeners are not notified (fail-fast).
- Implement retry logic in the listener (e.g., Spring Retry) or use a dead-letter approach.

**For cross-service async events (future):**
If events must cross service boundaries, use a message broker (outside scope of this skill — noted for future).

### 5. Model data using schema-per-service in MySQL 8
Each service owns its schema. No direct cross-service database access.

**Schema design:**
```sql
-- UserAuthService schema
CREATE SCHEMA auth;
USE auth;

CREATE TABLE users (
    id CHAR(36) PRIMARY KEY,  -- UUID
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_email (email),
    INDEX idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE roles (
    id CHAR(36) PRIMARY KEY,
    user_id CHAR(36) NOT NULL,
    role VARCHAR(50) NOT NULL,  -- 'ADMIN', 'USER', 'VENDOR'
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    UNIQUE KEY idx_user_role (user_id, role)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- OrderService schema (separate database/schema)
CREATE SCHEMA orders;
USE orders;

CREATE TABLE orders (
    id CHAR(36) PRIMARY KEY,
    customer_id CHAR(36) NOT NULL,
    total_price DECIMAL(10, 2) NOT NULL,
    status VARCHAR(50) DEFAULT 'PENDING',  -- PENDING, CONFIRMED, SHIPPED, DELIVERED
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    correlation_id CHAR(36),
    INDEX idx_customer_id (customer_id),
    INDEX idx_status (status),
    INDEX idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE order_items (
    id CHAR(36) PRIMARY KEY,
    order_id CHAR(36) NOT NULL,
    product_id CHAR(36) NOT NULL,  -- Reference to ProductService (foreign key semantically, not enforced)
    quantity INT NOT NULL,
    unit_price DECIMAL(10, 2) NOT NULL,
    FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
```

**Cross-service reference:** Use IDs only (e.g., `customer_id`, `product_id`). No foreign keys across databases.

### 6. Design caching strategy using Spring Cache + ConcurrentHashMap
Decide what to cache, TTL, eviction policy, and key design.

**Example caching design:**

```java
@Configuration
@EnableCaching
public class CacheConfig {

    // Cache for category list (immutable reference data)
    @Bean
    public CacheManager cacheManager() {
        SimpleCacheManager cacheManager = new SimpleCacheManager();

        cacheManager.setCaches(Arrays.asList(
            // Category cache: 1-hour TTL, 1000 max entries
            new ConcurrentMapCache("categories",
                new ConcurrentHashMap<>(1000), true),

            // User profile cache: 30-min TTL, 10k max entries
            new ConcurrentMapCache("userProfiles",
                new ConcurrentHashMap<>(10000), true),

            // Search results cache: 5-min TTL, 5k max entries
            new ConcurrentMapCache("searchResults",
                new ConcurrentHashMap<>(5000), true)
        ));

        return cacheManager;
    }
}

@Service
public class ProductService {

    @Cacheable(value = "categories", key = "'all'",
               unless = "#result == null || #result.isEmpty()")
    public List<Category> getAllCategories() {
        // Queries DB only on cache miss
        return categoryRepository.findAll();
    }

    @CacheEvict(value = "categories", key = "'all'")
    @Transactional
    public Category createCategory(CreateCategoryRequest req) {
        Category cat = categoryRepository.save(...);
        // Cache is invalidated after save
        return cat;
    }
}
```

**Caching policy:**
- **Reference data** (categories, roles): Long TTL (1 hour), large size.
- **User-specific data** (profile, preferences): Medium TTL (30 min), medium size.
- **Search/filter results**: Short TTL (5 min), large size (high turnover).
- **Do NOT cache** sensitive data (passwords, tokens, PII).
- **Key design:** Use meaningful, human-readable keys (e.g., `user:123` not random hash).
- **ConcurrentHashMap limits:** Do not exceed 100k entries per map (memory overhead).

### 7. Define error handling and RFC 7807 Problem Details
All error responses must follow RFC 7807 (Problem Details for HTTP APIs).

**Example error schema:**
```json
{
  "type": "https://api.example.com/problems/invalid-input",
  "title": "Invalid Input",
  "status": 400,
  "detail": "Email format is invalid",
  "instance": "/api/v1/users",
  "correlationId": "550e8400-e29b-41d4-a716-446655440000",
  "timestamp": "2026-07-04T10:30:00Z"
}
```

**In Spring Boot 3.x:**
```java
@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ProblemDetail> handleValidation(
            ValidationException ex, HttpServletRequest req) {

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
            HttpStatus.BAD_REQUEST,
            ex.getMessage()
        );
        problem.setType(URI.create("https://api.example.com/problems/invalid-input"));
        problem.setTitle("Validation Error");
        problem.setProperty("correlationId", MDC.get("correlationId"));
        problem.setProperty("timestamp", LocalDateTime.now());

        return ResponseEntity.badRequest().body(problem);
    }
}
```

### 8. Document architectural decisions in an ADR
Create an ADR (Architecture Decision Record) for each major design decision. See [templates/adr.md](./templates/adr.md).

**Example ADR topics:**
- Service boundaries (why is UserAuthService separate?).
- Event vs. synchronous RPC (why Spring Application Events?).
- Caching strategy (why ConcurrentHashMap, not Redis?).
- API versioning (why /api/v1/ URL versioning?).

### 9. Create a C4 component diagram
Sketch the system at multiple levels:
- **C1 System Context:** User, external systems, your app (1 box for all services).
- **C2 Container:** Database, API Gateway, microservices, frontend.
- **C3 Component:** Controllers, services, repositories within a microservice.
- **C4 Code:** Classes and methods.

Use PlantUML, Lucidchart, or Miro. Link the diagram in the ADR.

## Production standards checklist

- [ ] **Service boundaries:** Service has clear ownership, responsibility, and business domain.
- [ ] **OpenAPI spec:** All endpoints documented with request/response schemas, status codes, error examples.
- [ ] **Versioning:** API versioning strategy is defined (e.g., `/api/v1/`).
- [ ] **Event design:** Events are immutable records; naming follows `<Entity><Action>Event`; correlation IDs are included.
- [ ] **Event ordering:** `@TransactionalEventListener` with `phase = AFTER_COMMIT` ensures DB consistency.
- [ ] **Failure handling:** Listener exception handling is explicit (retry, dead-letter, logging).
- [ ] **Data ownership:** Each service owns one schema; no shared tables; cross-service refs are IDs only.
- [ ] **Caching:** Cache TTL, size limits, and eviction policy are specified; sensitive data is excluded.
- [ ] **Error format:** All errors follow RFC 7807 (ProblemDetail); include correlation ID and timestamp.
- [ ] **Distributed tradeoffs:** CAP/PACELC tradeoffs have been assessed for distributed design choices and recorded in the ADR (consistency vs availability vs latency).
- [ ] **Security:** API auth/authz is specified; input validation rules are clear; no secrets in config.
- [ ] **Observability:** Correlation IDs are propagated; logging points are identified.
- [ ] **ADR:** All major decisions are documented with context, rationale, and consequences.
- [ ] **C4 diagram:** System context and container diagrams exist and are linked in ADR.

## GOOD vs BAD examples

### Bad: Vague service design
```
Service: UserService
Does: User stuff
API: /users endpoint (to be determined)
Data: users table
```

### Good: Contract-first design with OpenAPI and event flows
```
Service: UserAuthService
Domain: User authentication and authorization
Ownership: Platform Security Team
Responsibilities:
  1. User registration with email validation
  2. JWT token generation (24h TTL)
  3. OAuth 2.0 provider integration
  4. RBAC: assign roles (ADMIN, USER, VENDOR)

Key Events Published:
  - UserRegisteredEvent (email verified)
  - UserRoleAssignedEvent (for audit)

Data: MySQL 8 schema `auth` (users, roles, sessions)
  - users: id (UUID), email, password_hash, created_at
  - roles: user_id, role (RBAC)

Caching:
  - Roles per user (30 min TTL, 10k entries)
  - Do NOT cache passwords or tokens

API Contracts (OpenAPI 3.x):
  POST /api/v1/users/register
  POST /api/v1/users/login
  POST /api/v1/users/{userId}/roles
  GET /api/v1/users/{userId} (requires auth)

Error handling: RFC 7807 ProblemDetail (400, 401, 403, 500)
```

### Bad: Event design without consideration for transaction boundaries
```java
@Service
public class OrderService {
    @Transactional
    public void createOrder(CreateOrderRequest req) {
        Order order = orderRepository.save(new Order(...));

        // ❌ Bad: Publishing synchronously; if listener throws, order is rolled back
        // and caller sees an error, even though order was created.
        eventPublisher.publishEvent(new OrderCreatedEvent(order));

        // ❌ Bad: If this line throws, event is published but order is rolled back
        inventoryService.reserve(order.getId());
    }
}
```

### Good: Event design with AFTER_COMMIT and explicit failure handling
```java
@Service
public class OrderService {
    private final OrderRepository orderRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public OrderResponse createOrder(CreateOrderRequest req) {
        // Order is persisted and committed FIRST
        Order order = orderRepository.save(new Order(...));
        MDC.put("correlationId", UUID.randomUUID().toString());

        // Event is published AFTER transaction commits
        eventPublisher.publishEvent(new OrderCreatedEvent(
            order.getId(),
            order.getCustomerId(),
            order.getItems(),
            order.getTotal(),
            LocalDateTime.now(),
            MDC.get("correlationId")
        ));

        return OrderResponse.from(order);
    }
}

@Service
public class InventoryEventListener {
    private final InventoryService inventoryService;

    // ✅ Good: Listener runs AFTER transaction is committed
    // If it fails, order is still in DB; retry or manual reconciliation is needed
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Retryable(maxAttempts = 3, backoff = @Backoff(delay = 1000))
    public void onOrderCreated(OrderCreatedEvent event) {
        log.info("Processing order creation: orderId={}, correlationId={}",
            event.orderId(), event.correlationId());

        inventoryService.reserveInventory(
            event.orderId(),
            event.items(),
            event.correlationId()
        );
    }

    @Recover
    public void recoverOrderCreated(OrderCreatedEvent event, Exception ex) {
        // ✅ Good: Explicit failure recovery (e.g., alert ops, create incident)
        log.error("Failed to process OrderCreatedEvent after retries. " +
            "Manual intervention required: orderId={}, error={}",
            event.orderId(), ex.getMessage());

        // TODO: Send alert to ops team (PagerDuty, Slack)
    }
}
```

### Bad: Caching without TTL or size limits
```java
@Cacheable("users")  // ❌ No TTL, unbounded size
public User getUser(String userId) {
    return userRepository.findById(userId);
}
```

### Good: Caching with explicit policy
```java
@Cacheable(value = "userProfiles",
           key = "#userId",
           unless = "#result == null",
           cacheManager = "cacheManager")  // Uses configured ConcurrentMapCache with 30min TTL, 10k entries
public User getUserProfile(String userId) {
    return userRepository.findById(userId).orElse(null);
}

@CacheEvict(value = "userProfiles", key = "#userId")
@Transactional
public User updateUserProfile(String userId, UpdateRequest req) {
    User user = userRepository.findById(userId).orElseThrow();
    user.setEmail(req.getEmail());
    return userRepository.save(user);
}
```

## Definition of Done for this phase

The design is complete when:
1. ✅ Service boundaries are defined and ownership is assigned.
2. ✅ OpenAPI 3.x spec is complete with all endpoints, request/response schemas, status codes.
3. ✅ API versioning strategy is documented.
4. ✅ Event types are defined (event class, correlation ID handling, publisher/listeners).
5. ✅ Event failure handling is explicit (retry, dead-letter, logging, alerts).
6. ✅ Database schema-per-service is designed (no cross-schema foreign keys).
7. ✅ Caching strategy is documented (what, TTL, size, eviction, key design).
8. ✅ Error handling follows RFC 7807 with examples.
9. ✅ ADR is written with context, options, decision, consequences.
10. ✅ C4 diagrams (context, container) are drawn and linked.
11. ✅ Security considerations are documented (authN, authZ, input validation, secrets management).
12. ✅ Design has been reviewed by platform/architecture team.
13. ✅ Ready for handoff to implementation phase.

## Bundled resources

- **[templates/adr.md](./templates/adr.md)** — Architecture Decision Record template with context, options, decision, consequences, and rollback plan.
- **[templates/openapi-skeleton.yaml](./templates/openapi-skeleton.yaml)** — OpenAPI 3.x specification skeleton with examples for CRUD endpoints, error responses, and security schemes.

---

*Last updated: 2026-07-04*
