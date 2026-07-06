# Feature: Product Filtering and Search
# REQ-2401, REQ-2402, REQ-2403

@bdd @product-filtering
Feature: Product Filtering and Search
  As a customer
  I want to filter and search for products by category, price, and keyword
  So that I can quickly find items I'm interested in

  Background:
    Given the product catalog contains at least 100 products
    And the following categories exist: Electronics, Home, Clothing, Sports
    And prices range from $10 to $5000
    And I am on the product listing page

  # REQ-2401: Filter by Category
  @happy-path @filtering
  Scenario: Customer filters products by a single category
    When I select "Electronics" from the category filter
    Then only electronics products are displayed
    And the filter shows "Electronics" as active
    And the result count is greater than 0
    And the URL contains "category=Electronics"

  @happy-path @filtering
  Scenario: Customer applies multiple category filters
    When I select "Electronics" from the category filter
    And I also select "Home" from the category filter
    Then products from both Electronics and Home categories are displayed
    And the filter shows both "Electronics" and "Home" as active

  @edge-case @filtering
  Scenario: Customer clears all filters
    Given I have applied the filters "Electronics" and "price=0-100"
    When I click the "Clear all filters" button
    Then all products are displayed again
    And all filters are reset
    And the URL has no filter parameters

  @error-case @filtering
  Scenario: No products match the selected filter
    When I select a category with no available products
    Then an empty state message is displayed: "No products match your filters"
    And a "Clear filters" button is shown to help the user reset

  # REQ-2402: Filter by Price Range
  @happy-path @filtering
  Scenario: Customer filters products by price range
    When I set the price filter to $100 - $500
    Then only products in that price range are displayed
    And the filter shows "$100 - $500" as active

  @edge-case @filtering
  Scenario: Customer applies overlapping price and category filters
    When I select the "Electronics" category
    And I set the price filter to $200 - $1000
    Then only electronics products within the price range are displayed
    And both filters are shown as active

  # REQ-2403: Search by Keyword
  @happy-path @search
  Scenario: Customer searches for products by keyword
    When I enter "wireless headphones" in the search box
    And I press Enter
    Then products matching "wireless headphones" are displayed within 200ms
    And results are sorted by relevance (exact title match first)
    And the search query is shown in the search box

  @happy-path @search
  Scenario: Search results are paginated
    Given a search for "shoes" returns 150 results
    When I view the search results page
    Then I see 20 results per page
    And pagination controls show "Page 1 of 8"
    And I can navigate to the next page

  @edge-case @search
  Scenario: Customer searches with special characters
    When I enter a query containing special characters: "iPad (2023) & stylus"
    And I press Enter
    Then the search is treated as literal text
    And results contain products matching the exact phrase
    And no SQL injection or parsing error occurs

  @security @search
  Scenario: Malicious input does not cause SQL injection
    When I enter a malicious query "%' OR '1'='1"
    And I press Enter
    Then the query is treated as literal text (input validated)
    And a security event is logged with the attempted injection
    And no database error is exposed to the user

  @edge-case @search
  Scenario: Search with empty query is rejected
    When I leave the search box empty
    And I press Enter
    Then the search is not executed
    And a validation message is shown: "Please enter a search term"

  # Performance and Observability
  @performance @search
  Scenario: Search response time is acceptable
    When I search for a popular keyword like "phone"
    Then the response is returned within 200ms at p95 percentile
    And the latency is recorded in application metrics

  @performance @filtering
  Scenario: Filter results are cached for performance
    When I apply a category filter
    Then the results are cached with a 5-minute TTL
    When the same filter is applied again within 5 minutes
    Then cached results are returned without hitting the database

  # Authorization
  @authorization @search
  Scenario: Unauthenticated customer can search products
    Given I am not logged in
    When I search for products
    Then I receive results (search is publicly available)

  @authorization @filtering
  Scenario: Filtered results respect regional availability
    Given I am a customer in the US
    When I apply the "Electronics" category filter
    Then only products available in the US are shown
    And products restricted to other regions are excluded

  # Error Handling
  @error-case @search
  Scenario: Backend search service is temporarily unavailable
    Given the search service is returning HTTP 503
    When I attempt to search
    Then a graceful error message is displayed: "Search is temporarily unavailable. Please try again later."
    And the user can still browse products by category

  @error-case @filtering
  Scenario: Invalid filter parameter in URL
    When I access the page with an invalid filter: "?category=INVALID"
    Then the invalid filter is ignored
    And the page loads normally showing all products
    And a debug log entry records the invalid parameter

---

## Notes

- All scenarios must be runnable in Cucumber 7 with Spring Boot test context.
- Data setup (Background) uses a DatabaseSeeder or @DataJpaTest with @Sql annotations.
- Performance scenarios (@performance) are validated via Spring MockMvc or Selenium with timing assertions.
- Security scenarios (@security) are validated by checking logs for injection attempts and verifying no error details leak to client.
- All searches and filters must include a correlation ID for distributed tracing (Spring Cloud Sleuth).

