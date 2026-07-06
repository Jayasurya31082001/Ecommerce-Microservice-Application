---
name: test-automation
description: 'Designs and implements a test pyramid with JUnit 5 unit tests, JUnit 5 integration tests using Testcontainers for MySQL 8,
 Cucumber 7 BDD scenarios tied to acceptance criteria, and Serenity BDD E2E tests (Screenplay or page-object) with built-in WebDriver management and enriched reporting.
 Enforces coverage gates, mutation testing, and flaky-test policies.
 Use this skill when writing unit/integration/E2E tests, designing test data strategies, setting up Testcontainers, creating Cucumber step definitions, or establishing quality gates.
 Triggers: unit test, integration test, Cucumber scenario, BDD test, test pyramid, Testcontainers, Serenity BDD, test coverage, mutation test, flaky test, test strategy.'
---

# Test Automation — Skill

## When to use / when NOT to use

**Use this skill when:**
- Writing JUnit 5 unit tests for services, mappers, validators.
- Setting up integration tests with real MySQL 8 (via Testcontainers).
- Creating Cucumber 7 step definitions that execute against real services.
- Building E2E tests via Selenium 4 with page-object pattern.
- Establishing code coverage gates (minimum 70% line, 60% branch coverage).
- Implementing mutation testing to validate test effectiveness.
- Triaging and fixing flaky tests.

**Do NOT use this skill for:**
- Test infrastructure setup (Docker, CI/CD) — use `deployment-cicd`.
- Implementation code — use `spring-boot-implementation`.
- Requirements or design — use earlier phases.

## Required inputs

Before you begin, have ready:
1. **Acceptance criteria (from requirements-engineering)** — each Cucumber scenario comes directly from Gherkin.
2. **API contracts and database schema** (from microservices-solution-design).
3. **Implementation code** (from spring-boot-implementation).
4. **Test data requirements** — what fixtures, seeding, or factories are needed.
5. **Performance baselines** — for load and stress testing.

If any of these are missing, request them before writing tests.

## Step-by-step procedure

### 1. Plan the test pyramid

A typical distribution (for a microservice):
```
        /\                E2E Tests (Serenity BDD)
       /  \               ~5% of tests, slowest, full UI
      /____\
       /  \              BDD/Integration Tests (Cucumber 7)
      /    \             ~15% of tests, moderate speed, API + DB
     /______\
      /    \            Unit Tests (JUnit 5)
     /      \           ~80% of tests, fast, isolated business logic
    /________\
```

**Guidelines:**
- **Unit tests:** Test a single method or class in isolation (mocks for external deps).
- **Integration tests:** Test a feature slice (controller → service → repository → DB).
- **E2E tests:** Test user workflows end-to-end (UI → API → DB → response).

### 2. Write unit tests (JUnit 5)

**Guidelines:**
- Test name follows: `<methodName>_<scenario>_<expectedOutcome>` (e.g., `calculateTotal_withDiscount_appliesPercentageCorrectly`).
- Arrange-Act-Assert pattern.
- Mock external dependencies (services, repositories, HTTP clients).
- Test happy path, edge cases, and error cases.

**Bad:**
```java
// ❌ Vague test name, no clear assertion
@Test
public void testOrderService() {
    OrderService service = new OrderService();
    Order order = service.create("cust-1", "prod-1", 5);
    assertNotNull(order);
}
```

**Good:**
```java
@DisplayName("OrderService.calculateTotal")
class OrderServiceCalculateTotalTest {

    private OrderService orderService;
    private PricingService mockPricingService;

    @BeforeEach
    void setup() {
        // ✅ Constructor injection for testability
        mockPricingService = mock(PricingService.class);
        orderService = new OrderService(mockPricingService);
    }

    @Test
    @DisplayName("should calculate total with 10% discount for high-value orders")
    void calculateTotal_highValueOrder_appliesDiscount() {
        // Arrange
        List<OrderItem> items = List.of(
            new OrderItem("prod-1", 5, new BigDecimal("100.00"))
        );
        when(mockPricingService.getDiscount(any())).thenReturn(new BigDecimal("0.10"));

        // Act
        BigDecimal total = orderService.calculateTotal(items);

        // Assert
        BigDecimal expected = new BigDecimal("450.00");  // 5 * 100 * (1 - 0.10)
        assertEquals(expected, total);
        verify(mockPricingService).getDiscount(items);
    }

    @Test
    @DisplayName("should return 0 for empty order")
    void calculateTotal_emptyOrder_returnsZero() {
        // Act
        BigDecimal total = orderService.calculateTotal(Collections.emptyList());

        // Assert
        assertEquals(BigDecimal.ZERO, total);
        verifyNoInteractions(mockPricingService);
    }

    @Test
    @DisplayName("should throw exception for negative quantity")
    void calculateTotal_negativeQuantity_throwsException() {
        // Arrange
        List<OrderItem> items = List.of(
            new OrderItem("prod-1", -5, new BigDecimal("100.00"))
        );

        // Act & Assert
        assertThrows(IllegalArgumentException.class,
            () -> orderService.calculateTotal(items));
    }
}
```

### 3. Write integration tests with Testcontainers (JUnit 5)

**Guidelines:**
- Use Testcontainers for MySQL 8 (real database, no mocking).
- Load test data via `@Sql` or factories.
- Test full service → repository → database flow.
- Keep test data isolated (transactions rolled back after each test).

**Bad:**
```java
// ❌ Mocking the repository defeats the purpose of integration testing
@Test
public void testCreateOrder() {
    OrderRepository mockRepo = mock(OrderRepository.class);
    OrderService service = new OrderService(mockRepo);

    Order order = service.create("cust-1", "prod-1", 5);

    verify(mockRepo).save(any());
}
```

**Good:**
```java
@SpringBootTest
@Testcontainers  // ✅ Use real MySQL 8 in a container
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@DisplayName("OrderService Integration Tests")
class OrderServiceIntegrationTest {

    // ✅ Spin up MySQL 8 in a container
    @Container
    static MySQLContainer<?> mysql = new MySQLContainer<>(DockerImageName.parse("mysql:8.0"))
        .withDatabaseName("testdb")
        .withUsername("testuser")
        .withPassword("testpass");

    @DynamicPropertySource
    static void registerMySQLProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
    }

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderRepository orderRepository;

    @Test
    @DisplayName("should persist order to database and publish event")
    @Transactional  // ✅ Rollback after test for isolation
    void createOrder_validRequest_persistsAndPublishesEvent() {
        // Arrange
        CreateOrderRequest request = new CreateOrderRequest(
            "cust-123",
            List.of(
                new OrderItemRequest("prod-1", 5, new BigDecimal("100.00"))
            )
        );

        // ✅ Capture published events
        ArgumentCaptor<OrderCreatedEvent> eventCaptor =
            ArgumentCaptor.forClass(OrderCreatedEvent.class);

        // Act
        Order order = orderService.createOrder(request, "corr-id-1");

        // Assert
        Order persisted = orderRepository.findById(order.getId()).orElse(null);
        assertNotNull(persisted);
        assertEquals("cust-123", persisted.getCustomerId());
        assertEquals(new BigDecimal("500.00"), persisted.getTotalPrice());
    }

    @Test
    @DisplayName("should list orders by customer")
    @Sql("/test-data/orders.sql")  // ✅ Load test data
    void listOrdersByCustomer_multipleOrders_returnsFiltered() {
        // Act
        Page<Order> orders = orderService.listOrdersByCustomer(
            "cust-123",
            PageRequest.of(0, 10)
        );

        // Assert
        assertEquals(3, orders.getTotalElements());
        assertTrue(orders.getContent().stream()
            .allMatch(o -> o.getCustomerId().equals("cust-123")));
    }

    @Test
    @DisplayName("should enforce database constraints (unique index)")
    @Sql("/test-data/customer.sql")
    void createOrder_duplicateCustomerEmail_throwsDataIntegrityException() {
        // Arrange
        CreateCustomerRequest request = new CreateCustomerRequest("john@example.com");

        // Act & Assert
        assertThrows(DataIntegrityViolationException.class,
            () -> customerService.createCustomer(request));
    }
}
```

**Testcontainers setup in `pom.xml`:**
```xml
<dependency>
    <groupId>org.testcontainers</groupId>
    <artifactId>testcontainers</artifactId>
    <version>1.19.0</version>
    <scope>test</scope>
</dependency>
<dependency>
    <groupId>org.testcontainers</groupId>
    <artifactId>mysql</artifactId>
    <version>1.19.0</version>
    <scope>test</scope>
</dependency>
```

### 4. Write BDD tests with Cucumber 7 and Spring

**Guidelines:**
- Cucumber `.feature` files match acceptance criteria from requirements-engineering.
- Step definitions are plain Java classes with `@Given`, `@When`, `@Then` methods.
- Use Spring's test context to inject services.
- Test against real endpoints (MockMvc or RestAssured).

**Feature file example:**
See [templates/scenario.feature](./templates/scenario.feature).

**Step definitions:**
```java
@SpringBootTest
@DisplayName("Create Order Steps")
public class CreateOrderSteps {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OrderRepository orderRepository;

    private ResultActions response;
    private String orderId;
    private String correlationId;

    @Given("I have a valid CreateOrderRequest")
    public void setupValidRequest() {
        correlationId = UUID.randomUUID().toString();
        MDC.put("correlationId", correlationId);
    }

    @When("I submit an order with {int} items")
    public void submitOrder(int itemCount) throws Exception {
        List<OrderItemRequest> items = new ArrayList<>();
        for (int i = 0; i < itemCount; i++) {
            items.add(new OrderItemRequest(
                "prod-" + i,
                1,
                new BigDecimal("100.00")
            ));
        }

        CreateOrderRequest request = new CreateOrderRequest("cust-123", items);

        response = mockMvc.perform(post("/api/v1/orders")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request))
            .header("X-Correlation-ID", correlationId));
    }

    @Then("the order is created with status {int}")
    public void verifyOrderCreated(int statusCode) throws Exception {
        response.andExpect(status().is(statusCode));

        // Extract orderId from response
        MvcResult result = response.andReturn();
        String content = result.getResponse().getContentAsString();
        OrderResponse orderResponse = objectMapper.readValue(content, OrderResponse.class);
        orderId = orderResponse.id();
    }

    @Then("the order is persisted to the database")
    public void verifyOrderPersisted() {
        Order persisted = orderRepository.findById(orderId).orElse(null);
        assertNotNull(persisted);
        assertEquals("cust-123", persisted.getCustomerId());
    }

    @Then("the response includes correlation ID")
    public void verifyCorrelationId() throws Exception {
        response.andExpect(header().exists("X-Correlation-ID"))
                .andExpect(header().string("X-Correlation-ID", correlationId));
    }
}
```


### 5. Write E2E tests with Serenity BDD

Serenity BDD provides higher-level abstractions over Selenium WebDriver, built-in WebDriver management, rich HTML reports, and first-class support for the Screenplay pattern. Use Serenity for stable, readable E2E suites that integrate with Cucumber or JUnit 5.

Guidelines:
- Prefer the Screenplay pattern for complex workflows; use classic Page Objects for simpler flows.
- Use Serenity's @Managed WebDriver and WebDriver management (no manual driver setup in tests).
- Use Serenity's WaitFor and Ensure utilities (or Awaitility) for deterministic waits; avoid Thread.sleep.
- Keep tests focused on user journeys (one primary assertion per scenario) and assert from the UI only what cannot be validated via API/DB faster.
- Use Serenity reports for traceability and attach screenshots on failures.

Page object / Screenplay example (simple PageObject usage):
```java
@SerenityTest
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CreateOrderSerenityE2ETest {

    @LocalServerPort
    private int port;

    @Managed
    WebDriver driver;

    @Steps
    OrderActions orderActions;

    @BeforeEach
    void setup() {
        orderActions.setBaseUrl("http://localhost:" + port);
    }

    @Test
    void createOrderWorkflow() {
        orderActions.openCreateOrderPage()
                    .enterCustomerId("cust-123")
                    .addItem("prod-1", 5, "100.00")
                    .addItem("prod-2", 2, "50.00")
                    .submit();

        orderActions.shouldSeeSuccessBanner("Order created successfully");
        String orderId = orderActions.extractOrderIdFromUrl();

        orderActions.openOrderList()
                    .filterByCustomer("cust-123");

        orderActions.orderListShouldContain(orderId);
    }
}
```

Screenplay example (recommended for complex flows):
```java
// Example actor-based Screenplay usage (sketch)
Actor user = Actor.named("customer");
user.can(BrowseTheWeb.with(new WebDriverFacade(managedDriver)));

user.attemptsTo(
    Navigate.to(createOrderPageUrl),
    Enter.theValue("cust-123").into(CustomerIdField),
    AddItem.called("prod-1").withQuantity(5).andPrice("100.00"),
    SubmitOrder.now()
);

user.should(seeThat(ThePage.title(), containsString("Order details")));
```

Serenity configuration and dependencies (pom.xml snippets):
```xml
<dependency>
  <groupId>io.serenity-bdd</groupId>
  <artifactId>serenity-core</artifactId>
  <version>3.5.0</version>
  <scope>test</scope>
</dependency>
<dependency>
  <groupId>io.serenity-bdd</groupId>
  <artifactId>serenity-junit5</artifactId>
  <version>3.5.0</version>
  <scope>test</scope>
</dependency>
<dependency>
  <groupId>io.serenity-bdd</groupId>
  <artifactId>serenity-screenplay</artifactId>
  <version>3.5.0</version>
  <scope>test</scope>
</dependency>
```

Best practices:
- Use Serenity's @Managed to avoid manual WebDriver lifecycle management and to centralize browser configuration in serenity.properties.
- Capture screenshots and logs on failures using Serenity attachments.
- Prefer verifying critical end-to-end flows via API/DB assertions in integration tests, and use E2E only for the high-value journeys that must exercise the UI.

See the bundled templates for examples (for example `templates/selenium-page-object.java` and `templates/junit-test.java`) and adapt them for Serenity Screenplay or Page Objects. If you prefer, add dedicated Serenity templates under references/ or templates/ in the repository.

### 6. Establish coverage gates and enforce quality

**In pom.xml (JaCoCo for code coverage):**
```xml
<plugin>
    <groupId>org.jacoco</groupId>
    <artifactId>jacoco-maven-plugin</artifactId>
    <version>0.8.8</version>
    <executions>
        <execution>
            <goals>
                <goal>prepare-agent</goal>
            </goals>
        </execution>
        <execution>
            <id>report</id>
            <phase>test</phase>
            <goals>
                <goal>report</goal>
            </goals>
        </execution>
        <execution>
            <id>jacoco-check</id>
            <goals>
                <goal>check</goal>
            </goals>
            <configuration>
                <rules>
                    <!-- ✅ Minimum coverage: 70% line, 60% branch -->
                    <rule>
                        <element>PACKAGE</element>
                        <excludes>
                            <exclude>*Test</exclude>
                        </excludes>
                        <limits>
                            <limit>
                                <counter>LINE</counter>
                                <value>COVEREDRATIO</value>
                                <minimum>0.70</minimum>
                            </limit>
                            <limit>
                                <counter>BRANCH</counter>
                                <value>COVEREDRATIO</value>
                                <minimum>0.60</minimum>
                            </limit>
                        </limits>
                    </rule>
                </rules>
            </configuration>
        </execution>
    </executions>
</plugin>
```

**Run tests with coverage:**
```bash
mvn clean test jacoco:report
# Open target/site/jacoco/index.html to view report
```

### 7. Implement mutation testing (PIT)

**In pom.xml:**
```xml
<plugin>
    <groupId>org.pitest</groupId>
    <artifactId>pitest-maven</artifactId>
    <version>1.14.0</version>
    <configuration>
        <targetClasses>
            <param>com.example.orderservice.service.*</param>
        </targetClasses>
        <targetTests>
            <param>com.example.orderservice.service.*Test</param>
        </targetTests>
        <mutators>
            <mutator>STRONGER</mutator>
        </mutators>
        <outputFormats>
            <outputFormat>HTML</outputFormat>
        </outputFormats>
    </configuration>
</plugin>
```

**Run mutation tests:**
```bash
mvn clean test org.pitest:pitest-maven:mutationCoverage
# Open target/pit-reports/index.html to view killed/survived mutants
```

### 8. Manage flaky tests

**Flaky test policy:**
1. Isolate flaky test (add `@Disabled` temporarily, log GitHub issue).
2. Investigate: async issues, timing, test order dependencies, environmental.
3. Fix: use `WebDriverWait`, `CountDownLatch`, or `Awaitility` for async.
4. Re-enable after fix confirmed in 5 consecutive runs.

**Example: fixing flaky test with Awaitility:**
```java
@Test
void createOrder_checkEventPublished_flaky() {
    // ❌ Flaky: event might not be published yet
    // OrderCreatedEvent event = captor.getValue();

    // ✅ Fixed: wait for event with timeout
    await()
        .atMost(Duration.ofSeconds(2))
        .pollInterval(Duration.ofMillis(100))
        .untilAsserted(() -> {
            verify(eventPublisher).publishEvent(any(OrderCreatedEvent.class));
        });
}
```

## Production standards checklist

- [ ] **Test pyramid:** 80% unit, 15% integration, 5% E2E distribution.
- [ ] **Unit tests:** Follow AAA (Arrange-Act-Assert); clear test names; isolated (mocked deps).
- [ ] **Integration tests:** Use Testcontainers for MySQL 8; @Transactional for isolation; real DB queries.
- [ ] **Cucumber steps:** Tied 1:1 to acceptance criteria; clear Given-When-Then flow.
- [ ] **E2E tests:** Page-object pattern; explicit waits (WebDriverWait, Awaitility); no hard sleeps.
- [ ] **Coverage gates:** Minimum 70% line, 60% branch coverage (enforced in CI).
- [ ] **Mutation testing:** All critical business logic tested (killed mutants > 75%).
- [ ] **Flaky test policy:** Investigation + fix or disable; no skipped tests in main branch.
- [ ] **Test data:** Factories or @Sql for reproducibility; no hardcoded IDs.
- [ ] **Test naming:** Clear intent; `<method>_<scenario>_<outcome>` pattern.
- [ ] **Assertions:** Specific error messages; avoid `assertTrue`/`assertFalse` where possible.

## GOOD vs BAD examples

See [templates/junit-test.java](./templates/junit-test.java) and [templates/selenium-page-object.java](./templates/selenium-page-object.java) for complete examples.

## Definition of Done for this phase

Testing is complete when:
1. ✅ All user stories have Cucumber scenarios (1:1 mapping to acceptance criteria).
2. ✅ All scenarios pass and are automated in CI.
3. ✅ Unit test coverage ≥ 70% line, ≥ 60% branch.
4. ✅ Integration tests cover service → DB flow with Testcontainers.
5. ✅ E2E tests cover critical user workflows.
6. ✅ Mutation testing confirms test effectiveness (>75% killed mutants).
7. ✅ No flaky tests (or flaky tests have GitHub issues + fix plan).
8. ✅ All tests pass locally and in CI.
9. ✅ Performance benchmarks documented (response time, throughput).
10. ✅ Ready for deployment.

## Bundled resources

- **[templates/junit-test.java](./templates/junit-test.java)** — Complete JUnit 5 unit test and integration test examples.
- **[templates/selenium-page-object.java](./templates/selenium-page-object.java)** — Page-object pattern with self-healing locators for E2E testing.
- **[templates/scenario.feature](./templates/scenario.feature)** — Cucumber 7 feature file aligned with acceptance criteria.

---

*Last updated: 2026-07-04*

