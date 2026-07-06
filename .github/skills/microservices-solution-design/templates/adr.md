# Architecture Decision Record (ADR)

**Status:** [Proposed | Accepted | Deprecated | Superseded by ADR-XXX]

**Date:** 2026-07-04

---

## Title
[One sentence describing the decision]

## Context
What is the issue that we are seeing that is motivating this decision or change?

### Background
Provide relevant context:
- Current system state
- What problem(s) we're facing
- What constraints we have (timeline, skills, budget, compliance)
- What stakeholders are involved

### Example
```
We are building an Order Service for an e-commerce microservices architecture.
The service must handle 100s of concurrent orders per second, with sub-200ms
response times. We need to decide whether to use synchronous REST calls to
Inventory Service or asynchronous events for inventory reservations.
```

## Decision
[Describe the decision we are making and why]

### Rationale
Why is this decision the best option among the alternatives we considered?

Key benefits:
- Benefit 1
- Benefit 2
- Benefit 3

### Example
```
Decision: Use Spring Application Events (@TransactionalEventListener) for
inter-service communication between OrderService and InventoryService.

Rationale:
1. Decoupling: OrderService is not blocked waiting for InventoryService response.
2. Consistency: @TransactionalEventListener(phase = AFTER_COMMIT) ensures order
   is persisted before inventory reservation starts.
3. Ordering: Events are processed in publish order; easy to implement retry logic.
4. Simplicity: No external dependencies (no message broker needed initially).
5. Scalability: Can migrate to Kafka/RabbitMQ later without changing service code.
```

## Consequences

### Positive
- Consequence 1: Benefit or improvement
- Consequence 2: Benefit or improvement

### Negative
- Risk 1: What could go wrong and how do we mitigate it?
- Risk 2: What could go wrong and how do we mitigate it?

### Example
```
Positive:
  - OrderService and InventoryService are decoupled.
  - No timeout issues if InventoryService is slow.
  - Event stream is audit trail for compliance.

Negative:
  - If InventoryService listener crashes, orders are created but inventory
    not reserved. Mitigation: Implement dead-letter queue in listener;
    alert ops team; manual reconciliation script.
  - No guarantee of "exactly-once" processing if listener retries.
    Mitigation: InventoryService idempotency key in event; idempotent updates.
```

## Alternatives Considered

### Alternative 1: Synchronous REST call
```
POST /api/v1/orders
  -> Order created
  -> Synchronous call to POST /api/v1/inventory/reserve
  -> Response to client
```
**Pros:** Simple, immediate feedback.
**Cons:** Tight coupling; inventory failure rolls back order; timeout risk.
**Rejected:** Too fragile for high-throughput system.

### Alternative 2: Message queue (Kafka/RabbitMQ)
```
OrderService publishes to topic "order.created"
InventoryService subscribes and reserves inventory
```
**Pros:** Scalable, durable, external audit trail.
**Cons:** Operational overhead (Kafka cluster); eventual consistency; compliance questions.
**Rejected:** Overkill for initial launch; can migrate later.

## Implementation Plan

### Phase 1: Design & Contract
- [ ] Define OrderCreatedEvent (fields, correlation ID).
- [ ] Define InventoryReservationListener (error handling, retry).
- [ ] Write ADR for this decision.

### Phase 2: Implementation
- [ ] Implement OrderService with ApplicationEventPublisher.
- [ ] Implement InventoryEventListener with @TransactionalEventListener.
- [ ] Add retry logic (@Retryable, exponential backoff).
- [ ] Add dead-letter handling (@Recover, logging, alerting).

### Phase 3: Testing
- [ ] Unit tests: event publishing, listener logic.
- [ ] Integration tests: transaction boundaries, event ordering.
- [ ] E2E tests: order creation, inventory reservation via Cucumber.

### Phase 4: Deployment
- [ ] Canary deployment to staging.
- [ ] Monitor event processing latency and error rates.
- [ ] Runbook for dead-letter recovery.

## Rollback Plan

If this decision causes problems:

1. **Immediate rollback:** Revert to synchronous REST calls (in OrderService).
   - Impact: Higher latency, increased coupling, but service works.
   - Timeline: 1-2 hours to revert and redeploy.

2. **Long-term:** Migrate to Kafka if in-process events become bottleneck.
   - Requires changes to event publishing (but listeners stay similar).

## Related Decisions

- ADR-001: Microservice boundaries
- ADR-002: API versioning strategy
- ADR-003: Caching strategy (Spring Cache + ConcurrentHashMap)

## References

- [Spring Application Events](https://docs.spring.io/spring-framework/docs/current/reference/html/core.html#context-functionality-events)
- [RFC 7491: Transactional Outbox Pattern](https://www.kamilgrzybek.com/design/the-outbox-pattern/)
- [Event Sourcing](https://martinfowler.com/eaaDev/EventSourcing.html)

---

## Approval

| Role | Name | Date | Comments |
|------|------|------|----------|
| Architecture Lead | [Name] | 2026-07-04 | Approved |
| Platform Tech Lead | [Name] | 2026-07-04 | Approved with note: monitor event latency |
| Security Lead | [Name] | 2026-07-04 | Approved, correlation IDs sufficient for audit |

---

**Next Review:** 2026-10-04 (quarterly architecture review)

**Status Updates:**
- 2026-07-04 [Author]: Initial draft
- [Date] [Author]: [Summary of changes]

