# User Story Template

## Story ID
`REQ-XXXX`

## Story Title
As a [persona], I want [action] so that [benefit].

## Description
One or two sentences providing context and business value.

## Acceptance Criteria (Gherkin format)
```gherkin
Feature: [Feature name]

  Scenario: [happy path scenario]
    Given [initial state]
    When [action]
    Then [expected outcome]

  Scenario: [edge case or error]
    Given [initial state]
    When [action]
    Then [expected outcome]
```

## Non-Functional Requirements

### Performance
- Response time target (e.g., <200ms p95).
- Throughput or QPS targets if applicable.

### Security & Authorization
- Authentication requirement (e.g., Spring Security, JWT).
- Authorization rules (e.g., user can only see their own data).
- Input validation rules (e.g., @Pattern, @Size, XSS prevention).
- PII handling or data sensitivity.

### Observability & Logging
- What must be logged? (e.g., user action, correlation ID, latency).
- Metrics to emit (e.g., cache hit ratio via Micrometer).
- Health/readiness check impact.

### Data & Caching
- New tables or schema changes.
- Caching strategy (Spring Cache, TTL, eviction policy, ConcurrentHashMap size limits).
- Data retention policy.

### Availability & Reliability
- Uptime target (if applicable).
- Failure modes and graceful degradation.
- Idempotency requirements (for async or retry scenarios).

## Data Impact
- [ ] New tables/schema
- [ ] Migrations required
- [ ] Indices needed
- [ ] Backward compatibility notes

## API Contract Sketch (informal)
### Request
```json
GET /api/v1/products?category=electronics&sort=price
Authorization: Bearer <token>
X-Correlation-ID: <uuid>
```

### Response
```json
{
  "status": 200,
  "data": [
    {
      "id": "prod-123",
      "name": "Wireless Headphones",
      "price": 89.99,
      "category": "electronics"
    }
  ],
  "pagination": {
    "total": 150,
    "limit": 20,
    "offset": 0
  },
  "correlationId": "<uuid>"
}
```

## Dependencies
- [ ] Blocking on REQ-XXXX (describe)
- [ ] Requires service/API from [team]

## Estimate
- **Story Points:** X
- **T-shirt Size:** S / M / L / XL

## Acceptance Checklist
- [ ] Story is INVEST-compliant.
- [ ] Gherkin scenarios are executable in Cucumber 7.
- [ ] Non-functional requirements are specific and measurable.
- [ ] No implementation details in criteria (e.g., "use Spring Cache" should not be in acceptance criteria).
- [ ] Data impact and API contract are sketched.
- [ ] No blocking external dependencies.
- [ ] Team has estimated the story.
- [ ] Approved by product owner.

---
**Assigned to:** [team/person]  
**Created:** [date]  
**Last updated:** [date]

