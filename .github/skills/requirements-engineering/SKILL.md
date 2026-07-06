---
name: requirements-engineering
description: 'Transforms feature ideas into INVEST-compliant user stories with Gherkin acceptance criteria that map directly to Cucumber 7 feature files and BDD test execution.
 Use this skill when gathering new requirements, writing acceptance criteria, defining non-functional targets, or establishing requirement traceability before design and development begin.
  Triggers: write user story, acceptance criteria, Gherkin scenario, BDD requirements, requirement traceability, non-functional requirements, Definition of Ready, feature specification.'
---

# Requirements Engineering — Skill

## When to use / when NOT to use

**Use this skill when:**
- A new feature request arrives and you need to convert it into one or more INVEST user stories.
- You are writing acceptance criteria that will become Cucumber 7 `.feature` files.
- You must capture non-functional requirements (performance, security, observability, data retention).
- You are establishing a Definition of Ready and requirement traceability (REQ-xxx IDs).

**Do NOT use this skill for:**
- Architectural decisions or API contract design (use `microservices-solution-design`).
- Implementation code or Spring Boot setup (use `spring-boot-implementation`).
- Test infrastructure or coverage analysis (use `test-automation`).

## Required inputs

Before you begin, have ready:
1. **Feature or change request** (from PM, customer, or product discovery).
2. **Target user personas** (who benefits from this feature?).
3. **Business goal** (why is this valuable?).
4. **Known constraints** (timeline, technical limitations, regulatory).
5. **Success metrics** (how will we measure success?).

If any of these are missing, ask clarifying questions before proceeding.

## Step-by-step procedure

### 1. Restate the requirement in one sentence
Write a clear, one-line summary. Example: *"As a customer, I want to filter products by category and price so that I can find relevant items quickly."*

### 2. Decompose into 1–3 user stories
Each story should deliver independent, valuable functionality. Use the template in [templates/user-story.md](./templates/user-story.md).

**Bad:**
```
User Story: Build the product filter feature.
```

**Good:**
```
User Story #REQ-2401: Filter products by category
As a customer, I want to filter the product list by category
so that I can narrow results to items I'm interested in.

Acceptance Criteria:
- GET /api/v1/products?category=electronics returns only electronics
- UI shows active filters and a "Clear filters" button
- Filtering works while paginating (offset + category param)
```

### 3. Write Gherkin acceptance criteria
Each story's acceptance criteria must be expressible as Cucumber 7 scenarios. Use the template in [templates/acceptance-criteria.feature](./templates/acceptance-criteria.feature).

**Bad:**
```
Acceptance Criteria:
- Filter should work
- Results should show quickly
```

**Good:**
```
Feature: Product Filtering by Category

  Scenario: Customer filters products by electronics category
    Given I am on the product listing page
    When I select "Electronics" from the category filter
    Then only electronics products are displayed
    And the URL contains "?category=Electronics"
    And the filter tag shows "Electronics" as active

  Scenario: Customer clears active filters
    Given I have applied the category filter "Home"
    When I click the "Clear filters" button
    Then all products are displayed again
    And the category filter is reset to "All"
```

### 4. Capture non-functional requirements
Document performance, security, observability, and data targets:
- **Performance:** Response time targets (e.g., filter API <200ms p95).
- **Availability:** Uptime targets, failover behavior.
- **Security:** Authentication, authorization, PII handling.
- **Observability:** What must be logged, correlation IDs, health checks.
- **Data retention:** How long are filters logged? Who can access?
- **Scalability:** Expected QPS, concurrent users.

**Example:**
```
Non-Functional Requirements:
- Filter API response time: <200ms p95, <500ms p99 (measured via Spring Actuator metrics).
- Requires user authentication (Spring Security); user can only see filters for their region.
- Log filter selections with correlation ID for auditing (structured JSON via SLF4J).
- Cached category list (Spring Cache + ConcurrentHashMap) with 1-hour TTL.
```

### 5. Define a requirement traceability ID
Assign a unique ID (e.g., `REQ-2401`) to each user story for cross-referencing in code, tests, and ADRs.

### 6. Establish Definition of Ready
A story is Ready when:
- [ ] Acceptance criteria are written in Gherkin and can be mapped to Cucumber scenarios.
- [ ] Non-functional requirements are specified (performance, security, observability).
- [ ] API contracts (request/response) are sketched (defer full OpenAPI to design phase).
- [ ] Data model impact is identified (new fields, migrations?).
- [ ] Requirement ID is assigned and linked in epic/backlog tool.
- [ ] No blocking dependencies; if there are, they are called out explicitly.
- [ ] Team has estimated the story (story points or t-shirt size).

## Production standards checklist

- [ ] **Traceability:** Every story has a unique REQ-xxx ID.
- [ ] **Gherkin syntax:** Scenarios are valid Gherkin and runnable in Cucumber 7 (no implementation-specific details like "click button ID #xyz").
- [ ] **INVEST:** Each story is Independent, Negotiable, Valuable, Estimable, Small, Testable.
- [ ] **Acceptance criteria:** At least 3 scenarios; covers happy path, edge cases, and error states.
- [ ] **Security:** Security requirements (authN, authZ, PII, secrets) are explicitly listed, not assumed.
- [ ] **Observability:** Logging and metrics targets are named (e.g., "cache hit ratio tracked via Micrometer").
- [ ] **API contract sketch:** Request/response examples are provided (even if informal; formal OpenAPI comes in design).
- [ ] **No implementation details:** Criteria do not prescribe "use Spring Cache" or "implement via stored proc"; they state the behavior.

## GOOD vs BAD examples

### Bad: Vague requirement without acceptance criteria
```
Story: Improve product search
Description: Users want to search products faster.
```

### Good: INVEST story with Gherkin acceptance criteria and NFRs
```
REQ-2402: Search products by keyword

As a customer, I want to search for products by keyword
so that I can quickly find items by name or description.

Acceptance Criteria:
  Given I am on the product listing page
  When I enter "wireless headphones" in the search box
  Then results are returned within 200ms (p95)
  And results are ranked by relevance (title match > description match)
  And I can paginate results (limit 20 per page)

  Given I enter a special character "%' OR '1'='1"
  Then the search is treated as literal text (input validation prevents injection)

  Given I am not authenticated
  When I perform a search
  Then I can still see results (no auth required for search)

Data Impact:
  - No schema change; query against existing product.name and product.description indices.

Non-Functional:
  - Performance: <200ms p95 for top 100 results (MySQL 8 with full-text index).
  - Logging: each search logged with user_id, query, result_count, latency_ms, correlation_id.
  - Caching: search results cached for 5 minutes (Spring Cache, ConcurrentHashMap, LRU eviction).
  - Security: input validated via Spring's @Pattern annotation; logged query is sanitized.

Dependencies: None (no blocking items).
Estimate: 5 story points (includes BE search endpoint, FE search box, Cucumber scenarios).
```

### Bad: Acceptance criteria tied to implementation
```
Acceptance Criteria:
  - Implement a REST endpoint GET /products/search
  - Use Spring Cache to cache results
  - Add a search box in React
```

### Good: Behavior-focused acceptance criteria
```
Feature: Product keyword search

  Scenario: Customer searches for products by keyword
    Given I am on the product listing page
    When I enter "headphones" in the search field
    And I press Enter
    Then product results matching "headphones" are displayed within 200ms
    And results are sorted by relevance (best matches first)

  Scenario: Search results are paginated
    Given search results contain more than 20 items
    When I view the search results page
    Then I see pagination controls
    And I can navigate to the next page

  Scenario: Search handles special characters safely
    Given I enter a malicious query "%' OR '1'='1"
    When I search
    Then the query is treated as literal text
    And no SQL injection occurs
    And a security event is logged
```

## Definition of Done for this phase

A requirement is complete when:
1. ✅ REQ-xxx ID is assigned and linked in the backlog.
2. ✅ User story follows the INVEST criteria.
3. ✅ 3+ Gherkin scenarios cover happy path, edge cases, and errors.
4. ✅ Non-functional requirements are documented (perf, security, observability, data).
5. ✅ Traceability: story can be cross-referenced in code (e.g., via `@REQ-2402` annotation on Cucumber steps).
6. ✅ Team has estimated the story.
7. ✅ Story has passed acceptance by product owner / stakeholder.
8. ✅ No blocking external dependencies (if any exist, they are captured as separate stories).
9. ✅ Data model impact assessed (new tables, migrations, indices).
10. ✅ Ready for handoff to design phase.

## Bundled resources

- **[templates/user-story.md](./templates/user-story.md)** — Blank user story template with INVEST criteria and non-functional section.
- **[templates/acceptance-criteria.feature](./templates/acceptance-criteria.feature)** — Cucumber 7 feature file template with common scenario patterns.

---

*Last updated: 2026-07-04*

