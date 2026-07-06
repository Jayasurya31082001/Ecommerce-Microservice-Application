# Create Order Feature
# REQ-2500: Create Order with Items

@bdd @order @critical
Feature: Create Order

  As a customer
  I want to create an order with one or more items
  So that I can purchase products from the catalog

  Background:
    Given the following products exist:
      | productId | name              | price  | quantity |
      | prod-1    | Wireless Mouse    | 25.00  | 100      |
      | prod-2    | USB-C Cable       | 15.00  | 200      |
      | prod-3    | Monitor Stand     | 49.99  | 50       |
    And I am authenticated as customer "cust-123"

  # Happy path: basic order creation
  @happy-path @smoke
  Scenario: Customer creates order with single item
    When I create an order with the following items:
      | productId | quantity | unitPrice |
      | prod-1    | 1        | 25.00     |
    Then the order is created successfully
    And the order total is 25.00
    And the order status is "PENDING"
    And inventory is reserved for the item

  # Happy path: multiple items
  @happy-path
  Scenario: Customer creates order with multiple items
    When I create an order with the following items:
      | productId | quantity | unitPrice |
      | prod-1    | 2        | 25.00     |
      | prod-2    | 3        | 15.00     |
    Then the order is created successfully
    And the order total is 95.00
    And the order contains 2 different products

  # Happy path: verify persistence
  @happy-path @persistence
  Scenario: Order is persisted to database
    When I create an order with the following items:
      | productId | quantity | unitPrice |
      | prod-1    | 5        | 25.00     |
    Then the order is created successfully
    And the order can be retrieved from the database
    And the order status is "PENDING"

  # Edge case: large order
  @edge-case
  Scenario: Customer creates large order (100+ items)
    When I create an order with the following items:
      | productId | quantity | unitPrice |
      | prod-1    | 50       | 25.00     |
      | prod-2    | 50       | 15.00     |
    Then the order is created successfully
    And the order total is 2000.00
    And the order contains 2 different products

  # Edge case: zero quantity should be rejected
  @edge-case @validation
  Scenario: Order with zero quantity is rejected
    When I attempt to create an order with the following items:
      | productId | quantity | unitPrice |
      | prod-1    | 0        | 25.00     |
    Then the order creation fails
    And the error is "Quantity must be greater than 0"

  # Edge case: empty order
  @edge-case @validation
  Scenario: Order with no items is rejected
    When I attempt to create an order with no items
    Then the order creation fails
    And the error is "Order must contain at least one item"

  # Edge case: very large price
  @edge-case
  Scenario: Order with very large total price
    When I create an order with the following items:
      | productId | quantity | unitPrice |
      | prod-3    | 100      | 49.99     |
    Then the order is created successfully
    And the order total is 4999.00

  # Validation: negative quantity
  @validation @security
  Scenario: Negative quantity is rejected
    When I attempt to create an order with the following items:
      | productId | quantity | unitPrice |
      | prod-1    | -5       | 25.00     |
    Then the order creation fails
    And the error is "Quantity must be greater than 0"

  # Validation: invalid product ID
  @validation
  Scenario: Non-existent product is rejected
    When I attempt to create an order with the following items:
      | productId | quantity | unitPrice |
      | prod-999  | 1        | 25.00     |
    Then the order creation fails
    And the error message contains "Product not found"

  # Validation: null/blank customer ID
  @validation @security
  Scenario: Missing customer ID is rejected
    When I attempt to create an order without a customer ID
    Then the order creation fails
    And the error is "Customer ID is required"

  # Security: SQL injection attempt
  @security @critical
  Scenario: SQL injection in product ID is sanitized
    When I attempt to create an order with the following items:
      | productId         | quantity | unitPrice |
      | prod-1'; DROP TABLE orders;-- | 1 | 25.00 |
    Then the order creation fails
    And no SQL injection occurs
    And a security event is logged

  # Performance: response time SLA
  @performance @non-functional
  Scenario: Order creation completes within SLA
    When I create an order with the following items:
      | productId | quantity | unitPrice |
      | prod-1    | 10       | 25.00     |
    Then the order is created successfully
    And the response time is less than 500ms

  # Performance: caching
  @performance @non-functional
  Scenario: Repeated orders use cached product data
    Given I have created 10 orders with product "prod-1"
    When I create another order with product "prod-1"
    Then the response time is less than 100ms
    And the database is queried fewer times

  # Observability: correlation ID is included
  @observability
  Scenario: Order creation includes correlation ID
    When I create an order with the following items:
      | productId | quantity | unitPrice |
      | prod-1    | 1        | 25.00     |
    Then the order is created successfully
    And the response includes a correlation ID
    And the correlation ID is logged in the application logs

  # Event: order created event is published
  @event @integration
  Scenario: Order created event is published
    When I create an order with the following items:
      | productId | quantity | unitPrice |
      | prod-1    | 1        | 25.00     |
      | prod-2    | 2        | 15.00     |
    Then the order is created successfully
    And an OrderCreatedEvent is published
    And the event contains the order ID, customer ID, and items
    And the event is processed by the inventory service

  # Integration: inventory reservation
  @integration @critical
  Scenario: Inventory is reserved after order creation
    Given "prod-1" has 50 units in stock
    When I create an order with the following items:
      | productId | quantity | unitPrice |
      | prod-1    | 10       | 25.00     |
    Then the order is created successfully
    And inventory for "prod-1" is reduced to 40 units
    And an inventory reservation is recorded

  # Integration: insufficient inventory
  @integration @edge-case
  Scenario: Order is created but inventory reservation fails
    Given "prod-1" has 5 units in stock
    When I create an order with the following items:
      | productId | quantity | unitPrice |
      | prod-1    | 10       | 25.00     |
    Then the order is created successfully
    But the inventory reservation fails
    And an alert is sent to the operations team
    And the order is flagged for manual review

  # Idempotency: duplicate requests
  @idempotency @edge-case
  Scenario: Duplicate order requests return same result
    When I create an order with idempotency key "idem-key-1":
      | productId | quantity | unitPrice |
      | prod-1    | 1        | 25.00     |
    Then the order is created successfully
    And the order ID is "order-123"
    When I create another order with the same idempotency key "idem-key-1":
      | productId | quantity | unitPrice |
      | prod-1    | 1        | 25.00     |
    Then the same order ID is returned
    And only one order is in the database

  # Authorization: unauthorized access
  @authorization @security
  Scenario: Unauthenticated user cannot create order
    When I attempt to create an order without authentication
    Then the request fails with status 401
    And the error is "Unauthorized"

  # Authorization: user can only create orders for themselves
  @authorization @security
  Scenario: User cannot create order for another customer
    When I attempt to create an order for customer "cust-456"
    Then the request fails with status 403
    And the error is "Forbidden: cannot create order for another customer"

---

## Test Data Notes

- Products are seeded at test startup via @DataJpaTest fixtures or DatabaseSeeder.
- Customer authentication is mocked or uses test token.
- Order IDs are UUIDs; search by correlation ID if needed.
- Database is cleaned up after each scenario (@Transactional rollback).

## Step Implementation Notes

- Given steps: load test data, setup state, initialize mocks.
- When steps: call API (POST /api/v1/orders) or page object methods.
- Then steps: assert response, database state, event publishing, inventory changes.
- Response assertions: use hamcrest matchers (assertThat) for clarity.
- Database assertions: query repository directly or use testcontainers.
- Event assertions: capture via ArgumentCaptor or message queue mock.

