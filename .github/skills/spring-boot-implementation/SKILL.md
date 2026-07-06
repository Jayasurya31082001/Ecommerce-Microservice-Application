---
name: spring-boot-implementation
description: 'Implements Spring Boot 3.x microservices with Java 17 using layered architecture, constructor injection, @Transactional boundaries,
 Domain Events via ApplicationEventPublisher, Spring Cache integration, RFC 7807 error handling, and Bean Validation. Enforces security best practices and
 production-grade observability.
 Use this skill when writing controllers, services, repositories, event listeners, integrating Spring Cache or @Transactional logic, or implementing error handling and API clients.
 Triggers: Spring Boot implementation, REST controller, service layer, repository, event listener, transactional, Spring Cache, API client, error handling, validation.'
---

# Spring Boot Implementation — Skill

## When to use / when NOT to use

**Use this skill when:**
 - Implementing REST controllers, service classes, or repository layers in Spring Boot 3.x.
 - Publishing or listening to domain events via Spring Application Events.
 - Integrating Spring Cache + ConcurrentHashMap for performance.
 - Writing error handling using RFC 7807 ProblemDetail.
 - Building typed API clients for consuming REST endpoints.
 - Adding input validation via Bean Validation annotations.

**Do NOT use this skill for:**
- Design-phase decisions (use `microservices-solution-design`).
- Test code or test strategy (use `test-automation`).
- DevOps or deployment configuration (use `deployment-cicd`).

## Required inputs

Before you begin, have ready:
1. **Design documents:** OpenAPI spec, ADR, domain model sketch.
2. **User stories and acceptance criteria** (from requirements-engineering).
3. **Service boundary and ownership** (from microservices-solution-design).
4. **Data schema** (MySQL 8 tables with indices).
5. **Caching and event design** (TTL, key patterns, event classes).

If any of these are missing, request them before starting implementation.

## Step-by-step procedure

### 1. Lay out the Spring Boot 3.x project structure

Follow standard layered architecture:
```
src/main/java/com/example/orderservice/
├── OrderServiceApplication.java          (main entry point)
├── config/
│   ├── CacheConfig.java                 (Spring Cache beans)
│   ├── SecurityConfig.java              (Spring Security)
│   ├── WebConfig.java                   (CORS, Jackson, etc.)
│   └── ApplicationProperties.java       (custom @ConfigurationProperties)
├── controller/
│   ├── OrderController.java             (REST endpoints)
│   └── GlobalExceptionHandler.java      (RFC 7807 error handling)
├── service/
│   ├── OrderService.java                (business logic)
│   ├── InventoryClient.java             (client to external service)
│   └── [Service]EventPublisher.java     (event publishing wrappers)
├── event/
│   ├── OrderCreatedEvent.java           (domain events)
│   ├── OrderEventListener.java          (@TransactionalEventListener)
│   └── InventoryEventListener.java
├── repository/
│   ├── OrderRepository.java             (Spring Data JPA)
│   ├── OrderItemRepository.java
│   └── OrderSpecifications.java         (JPA Criteria / Query DSL)
├── model/
│   ├── entity/
│   │   ├── Order.java                   (JPA entity)
│   │   └── OrderItem.java
│   ├── dto/
│   │   ├── CreateOrderRequest.java      (request DTO)
│   │   ├── OrderResponse.java           (response DTO)
│   │   └── OrderItemDTO.java
│   └── domain/
│       ├── OrderStatus.java             (enum or value object)
│       └── Money.java                   (value object)
├── mapper/
│   └── OrderMapper.java                 (DTO <-> Entity mapping)
├── validation/
│   ├── OrderValidator.java              (custom validation)
│   └── NotExistsValidator.java          (custom @NotExists annotation)
└── util/
    └── CorrelationIdUtil.java           (distributed tracing helpers)
```

### 2. Implement the controller layer (REST endpoints)

**Guidelines:**
- Constructor injection only (no @Autowired on fields).
- Use Spring Web's `@RestController`, `@RequestMapping`.
- Validate input via `@Valid` and custom validators.
- Return appropriate HTTP status codes.
- Include correlation ID in response headers and body.

**Bad:**
```java
@RestController
@RequestMapping("/orders")
public class OrderController {

    @Autowired  // ❌ Field injection is harder to test
    private OrderService orderService;

    @PostMapping
    public ResponseEntity<?> createOrder(
            @RequestParam String customerId,  // ❌ Query param for body data
            @RequestParam String productId,
            @RequestParam int quantity) {

        Order order = orderService.create(customerId, productId, quantity);
        // ❌ No error handling, no correlation ID, no DTO mapping
        return ResponseEntity.ok(order);
    }
}
```

**Good:**
```java
@RestController
@RequestMapping("/api/v1/orders")
@Validated
public class OrderController {

    private final OrderService orderService;
    private final OrderMapper orderMapper;

    // ✅ Constructor injection
    public OrderController(OrderService orderService, OrderMapper orderMapper) {
        this.orderService = orderService;
        this.orderMapper = orderMapper;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @Valid @RequestBody CreateOrderRequest request,
            HttpServletRequest httpRequest) {

        String correlationId = MDC.get("correlationId");

        // ✅ Service call with validated input
        Order order = orderService.createOrder(request, correlationId);

        // ✅ Map entity to response DTO
        OrderResponse response = orderMapper.toResponse(order);

        // ✅ Return 201 with Location header
        return ResponseEntity
            .created(URI.create("/api/v1/orders/" + order.getId()))
            .header("X-Correlation-ID", correlationId)
            .body(response);
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<OrderResponse> getOrder(
            @PathVariable @NotBlank String orderId) {

        Order order = orderService.getOrderById(orderId)
            .orElseThrow(() -> new OrderNotFoundException(orderId));

        return ResponseEntity.ok(orderMapper.toResponse(order));
    }
}
```

### 3. Implement the service layer with @Transactional boundaries

**Guidelines:**
- Business logic lives in the service, not the controller.
- Use `@Transactional` at the method level for transaction management.
- Keep service methods focused (single responsibility).
- Publish domain events within transactional methods.
- Use constructor injection for dependencies.

**Bad:**
```java
@Service
public class OrderService {

    @Autowired
    OrderRepository orderRepository;

    @Autowired
    ApplicationEventPublisher eventPublisher;

    public Order create(String customerId, String productId, int qty) {
        // ❌ No @Transactional, no event publishing, no input validation
        Order order = new Order(customerId, productId, qty);
        return orderRepository.save(order);
    }
}
```

**Good:**
```java
@Service
@Slf4j
public class OrderService {

    private final OrderRepository orderRepository;
    private final InventoryClient inventoryClient;
    private final ApplicationEventPublisher eventPublisher;
    private final OrderMapper orderMapper;

    public OrderService(
            OrderRepository orderRepository,
            InventoryClient inventoryClient,
            ApplicationEventPublisher eventPublisher,
            OrderMapper orderMapper) {
        this.orderRepository = orderRepository;
        this.inventoryClient = inventoryClient;
        this.eventPublisher = eventPublisher;
        this.orderMapper = orderMapper;
    }

    @Transactional  // ✅ Transaction boundary
    public Order createOrder(CreateOrderRequest request, String correlationId) {
        // ✅ Validation is done; input is trusted

        // 1. Calculate total price and validate
        BigDecimal totalPrice = request.getItems().stream()
            .map(item -> item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        // 2. Persist order to database
        Order order = new Order(
            UUID.randomUUID().toString(),
            request.getCustomerId(),
            request.getItems(),
            totalPrice,
            OrderStatus.PENDING,
            LocalDateTime.now(),
            correlationId
        );

        orderRepository.save(order);
        log.info("Order created: orderId={}, customerId={}, total={}, correlationId={}",
            order.getId(), order.getCustomerId(), totalPrice, correlationId);

        // 3. Publish event (listeners run AFTER transaction commits)
        eventPublisher.publishEvent(new OrderCreatedEvent(
            order.getId(),
            order.getCustomerId(),
            request.getItems(),
            totalPrice,
            LocalDateTime.now(),
            correlationId
        ));

        return order;
    }

    @Transactional(readOnly = true)
    public Optional<Order> getOrderById(String orderId) {
        return orderRepository.findById(orderId);
    }
}
```

### 4. Implement the repository layer (Spring Data JPA)

**Guidelines:**
- Use Spring Data JPA interfaces (extend `JpaRepository` or `PagingAndSortingRepository`).
- Define custom query methods or use Specifications for complex queries.
- Use named projections for read-only queries.
- Never expose entities directly to the controller; use DTOs.

**Bad:**
```java
// ❌ Custom SQL queries (hard to maintain)
@Repository
public class OrderRepository {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    public List<Order> findByCustomer(String customerId) {
        String sql = "SELECT * FROM orders WHERE customer_id = ?";
        return jdbcTemplate.query(sql, new OrderRowMapper(), customerId);
    }
}
```

**Good:**
```java
@Repository
public interface OrderRepository extends JpaRepository<Order, String>, JpaSpecificationExecutor<Order> {

    // ✅ Spring Data auto-implements from method name
    List<Order> findByCustomerId(String customerId);

    // ✅ With pagination
    Page<Order> findByCustomerIdAndStatus(String customerId, OrderStatus status, Pageable pageable);

    // ✅ With Specification for complex queries
    // Usage: repo.findAll(OrderSpecifications.byStatusAndDateRange(...))
}

@Repository
public class OrderSpecifications {

    public static Specification<Order> byStatusAndDateRange(
            OrderStatus status,
            LocalDateTime startDate,
            LocalDateTime endDate) {

        return (root, query, cb) -> cb.and(
            cb.equal(root.get("status"), status),
            cb.between(root.get("createdAt"), startDate, endDate)
        );
    }
}
```

### 5. Implement domain events and event listeners

**Guidelines:**
- Events are immutable records or classes.
- Include correlation ID for distributed tracing.
- Use `@TransactionalEventListener(phase = AFTER_COMMIT)` for guaranteed ordering.
- Implement retry logic in listeners (e.g., `@Retryable`).
- Implement failure recovery (e.g., `@Recover` or dead-letter).

See [examples/event-listener.java](./examples/event-listener.java) for a complete example.

**Key points:**
```java
// ✅ Event is immutable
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

// ✅ Listener runs AFTER transaction commits
@Component
public class InventoryEventListener {

    private final InventoryService inventoryService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Retryable(
        maxAttempts = 3,
        backoff = @Backoff(delay = 1000, multiplier = 2.0)
    )
    public void onOrderCreated(OrderCreatedEvent event) {
        MDC.put("correlationId", event.correlationId());

        inventoryService.reserveInventory(
            event.orderId(),
            event.items(),
            event.correlationId()
        );
    }

    // ✅ Failure recovery
    @Recover
    public void recoverOrderCreated(Exception ex, OrderCreatedEvent event) {
        log.error("Failed to process OrderCreatedEvent after retries. " +
            "Manual intervention required: orderId={}, error={}",
            event.orderId(), ex.getMessage(), ex);

        // Send alert to ops team
        alertService.sendAlert(
            AlertLevel.CRITICAL,
            "Order inventory reservation failed",
            String.format("Order %s requires manual inventory reservation", event.orderId())
        );
    }
}
```

### 6. Implement error handling with RFC 7807

**Guidelines:**
- All errors return a `ProblemDetail` response.
- Include correlation ID, timestamp, and type URI.
- Never expose stack traces to the client.
- Log full error details server-side.

**Bad:**
```java
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map> handleException(Exception ex) {
        // ❌ Exposes stack trace
        return ResponseEntity.status(500).body(Map.of(
            "error", ex.getClass().getName(),
            "message", ex.getMessage(),
            "stackTrace", ex.getStackTrace()
        ));
    }
}
```

**Good:**
```java
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ProblemDetail> handleValidation(
            ValidationException ex,
            HttpServletRequest request) {

        String correlationId = MDC.get("correlationId");

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
            HttpStatus.BAD_REQUEST,
            ex.getMessage()
        );
        problem.setType(URI.create("https://api.example.com/problems/validation-error"));
        problem.setTitle("Validation Error");
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("correlationId", correlationId);
        problem.setProperty("timestamp", LocalDateTime.now());

        log.warn("Validation error: correlationId={}, message={}",
            correlationId, ex.getMessage());

        return ResponseEntity.badRequest().body(problem);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(
            ResourceNotFoundException ex,
            HttpServletRequest request) {

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
            HttpStatus.NOT_FOUND,
            ex.getMessage()
        );
        problem.setType(URI.create("https://api.example.com/problems/not-found"));
        problem.setTitle("Resource Not Found");
        problem.setProperty("correlationId", MDC.get("correlationId"));
        problem.setProperty("timestamp", LocalDateTime.now());

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(problem);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleGeneric(
            Exception ex,
            HttpServletRequest request) {

        String correlationId = MDC.get("correlationId");

        // ❌ Log full details server-side
        log.error("Internal server error: correlationId={}, path={}, method={}",
            correlationId, request.getRequestURI(), request.getMethod(), ex);

        // ✅ Return generic error to client (no stack trace)
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "An internal error occurred. Please contact support with correlation ID: " + correlationId
        );
        problem.setType(URI.create("https://api.example.com/problems/internal-error"));
        problem.setTitle("Internal Server Error");
        problem.setProperty("correlationId", correlationId);
        problem.setProperty("timestamp", LocalDateTime.now());

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(problem);
    }
}
```

### 7. Implement input validation

**Guidelines:**
- Use Bean Validation (Jakarta Validation) annotations on DTOs.
- Add custom validators for complex logic.
- Validate at the controller layer via `@Valid`.

**Bad:**
```java
@PostMapping
public ResponseEntity<?> createOrder(@RequestBody CreateOrderRequest request) {
    // ❌ No validation
    if (request.getCustomerId() == null) {
        // Manual validation scattered everywhere
        return ResponseEntity.badRequest().build();
    }
    ...
}
```

**Good:**
```java
public record CreateOrderRequest(
    @NotBlank(message = "customerId is required")
    String customerId,

    @NotEmpty(message = "at least one item is required")
    List<OrderItemRequest> items
) {}

public record OrderItemRequest(
    @NotBlank
    String productId,

    @Positive(message = "quantity must be greater than 0")
    Integer quantity,

    @DecimalMin(value = "0.01")
    BigDecimal unitPrice
) {}

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @Valid @RequestBody CreateOrderRequest request,  // ✅ @Valid triggers validation
            HttpServletRequest httpRequest) {

        // If we reach here, request is valid
        Order order = orderService.createOrder(request, MDC.get("correlationId"));
        return ResponseEntity.created(URI.create("/api/v1/orders/" + order.getId()))
            .body(orderMapper.toResponse(order));
    }
}
```

### 8. Implement Spring Cache integration

**Guidelines:**
- Use Spring Cache abstraction (`@Cacheable`, `@CacheEvict`).
- Configure ConcurrentHashMap with size limits and TTL.
- Design cache keys to be meaningful and collide-free.
- Invalidate cache on updates.

See [templates/rest-endpoint-skeleton.md](./templates/rest-endpoint-skeleton.md) for caching examples.



### 10. Add observability: structured logging and correlation IDs

**Guidelines:**
- Use SLF4J with Logback or Log4j2 for structured logging.
- Include correlation ID in all logs (via MDC).
- Emit metrics to Micrometer (e.g., request latency, cache hit ratio).
- Implement health checks (liveness and readiness probes).

**Example (Logback configuration):**
```xml
<!-- logback-spring.xml -->
<configuration>
  <appender name="STDOUT" class="ch.qos.logback.core.ConsoleAppender">
    <encoder>
      <pattern>%d{ISO8601} [%thread] %-5level %logger{36} [%X{correlationId}] %msg%n</pattern>
    </encoder>
  </appender>

  <root level="INFO">
    <appender-ref ref="STDOUT" />
  </root>
</configuration>
```

**In code:**
```java
@Component
@Slf4j
public class CorrelationIdFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String correlationId = request.getHeader("X-Correlation-ID");
        if (correlationId == null) {
            correlationId = UUID.randomUUID().toString();
        }

        // ✅ Store in MDC for all subsequent logs
        MDC.put("correlationId", correlationId);
        response.setHeader("X-Correlation-ID", correlationId);

        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove("correlationId");
        }
    }
}

@RestController
public class OrderController {

    @PostMapping("/api/v1/orders")
    public ResponseEntity<OrderResponse> createOrder(
            @Valid @RequestBody CreateOrderRequest request) {

        log.info("Creating order for customer: {}", request.getCustomerId());

        Order order = orderService.createOrder(request, MDC.get("correlationId"));

        log.info("Order created successfully: orderId={}, total={}",
            order.getId(), order.getTotal());

        return ResponseEntity.created(...).body(...);
    }
}
```

## Production standards checklist

- [ ] **Constructor injection:** All dependencies injected via constructor, no `@Autowired` on fields.
- [ ] **@Transactional boundaries:** Methods clearly marked; phase specified for event listeners.
- [ ] **Event publishing:** Events include correlation ID; listeners use `@TransactionalEventListener(phase = AFTER_COMMIT)`.
- [ ] **Error handling:** All endpoints handle errors; RFC 7807 ProblemDetail returned.
- [ ] **Input validation:** DTOs use Bean Validation annotations; controllers use `@Valid`.
- [ ] **Spring Cache:** Caching strategy documented; TTL and size limits specified.
- [ ] **Observability:** Correlation ID in all logs; metrics emitted; health checks implemented.
- [ ] **DTO mapping:** Entities not exposed to clients; DTOs used for request/response.
- [ ] **Security:** No secrets in code; input validated; authN/authZ enforced.
- [ ] **README:** Local setup, build, run, and test commands documented.

## GOOD vs BAD examples

See [examples/event-listener.java](./examples/event-listener.java) for a complete, production-grade event listener example.

## Definition of Done for this phase

Implementation is complete when:
1. ✅ All endpoints implemented and documented in OpenAPI spec.
2. ✅ Controller, service, repository layers are separated and follow layered architecture.
3. ✅ Constructor injection used throughout; no field injection.
4. ✅ @Transactional boundaries are explicit and correct.
5. ✅ Events are published from services; listeners use @TransactionalEventListener.
6. ✅ All error responses follow RFC 7807.
7. ✅ Input validation via Bean Validation; @Valid used in controllers.
8. ✅ Spring Cache integrated with size and TTL limits.
9. ✅ Correlation IDs propagated and logged.
10. ✅ API client is typed and handles errors.
11. ✅ Security best practices: no secrets, input validated, authN/authZ enforced.
12. ✅ All code has been peer-reviewed.
13. ✅ Ready for test-automation phase.

## Bundled resources

- **[templates/rest-endpoint-skeleton.md](./templates/rest-endpoint-skeleton.md)** — REST controller, service, and caching implementation skeleton.
- **[examples/event-listener.java](./examples/event-listener.java)** — Complete, production-grade event listener with retry and recovery.

Note: Frontend implementation guidance has been moved to the separate skill `frontend-implementation` at `./../frontend-implementation/SKILL.md` — use that skill for React + TypeScript patterns and typed API clients.

---

*Last updated: 2026-07-04*

