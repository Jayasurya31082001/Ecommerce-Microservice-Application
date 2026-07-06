package com.example.orderservice.e2e.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;
import java.util.List;

/**
 * ✅ PAGE OBJECT PATTERN WITH SELF-HEALING LOCATORS
 *
 * Benefits:
 * 1. Encapsulates page structure (locators, navigation, interactions).
 * 2. Self-healing: if primary locator fails, fallback strategies are tried.
 * 3. Explicit waits: no hard sleeps, reduces flaky tests.
 * 4. Reusable across multiple tests.
 */
public class CreateOrderPage {

    private final WebDriver driver;
    private final WebDriverWait wait;
    private final String baseUrl;

    // ✅ Primary and fallback locators for each element
    private static final By CUSTOMER_ID_INPUT = By.id("customerId");
    private static final By CUSTOMER_ID_INPUT_FALLBACK = By.name("customer");

    private static final By ADD_ITEM_BUTTON = By.id("addItem");
    private static final By ADD_ITEM_BUTTON_FALLBACK = By.xpath("//button[contains(text(), 'Add Item')]");

    private static final By PRODUCT_ID_INPUT = By.id("productId");
    private static final By QUANTITY_INPUT = By.id("quantity");
    private static final By UNIT_PRICE_INPUT = By.id("unitPrice");

    private static final By SUBMIT_BUTTON = By.id("submitOrder");
    private static final By SUBMIT_BUTTON_FALLBACK = By.xpath("//button[@type='submit'][contains(text(), 'Submit')]");

    private static final By SUCCESS_MESSAGE = By.className("success-banner");
    private static final By ERROR_MESSAGE = By.className("error-banner");

    public CreateOrderPage(WebDriver driver, String baseUrl) {
        this.driver = driver;
        this.baseUrl = baseUrl;
        this.wait = new WebDriverWait(driver, Duration.ofSeconds(10));
    }

    /**
     * Navigate to Create Order page
     */
    public void navigate() {
        driver.navigate().to(baseUrl + "/orders/create");

        // ✅ Wait for page to load
        waitForElement(CUSTOMER_ID_INPUT);
    }

    /**
     * Enter customer ID with self-healing
     */
    public void enterCustomerId(String customerId) {
        WebElement input = findElementWithFallback(CUSTOMER_ID_INPUT, CUSTOMER_ID_INPUT_FALLBACK);

        // ✅ Clear existing text
        input.clear();

        // ✅ Enter text and verify
        input.sendKeys(customerId);

        // ✅ Verify input was set (flaky fix: retry if not set)
        waitUntil(driver -> input.getAttribute("value").equals(customerId),
            "Customer ID was not set correctly");
    }

    /**
     * Add an order item with retry logic
     */
    public void addItem(String productId, int quantity, String unitPrice) {
        // ✅ Click "Add Item" button with retry
        WebElement addButton = findElementWithFallback(ADD_ITEM_BUTTON, ADD_ITEM_BUTTON_FALLBACK);
        clickWithRetry(addButton, 3);

        // ✅ Fill in item fields (they appear dynamically)
        int itemIndex = driver.findElements(By.className("order-item")).size() - 1;

        By productInput = By.id("item-" + itemIndex + "-productId");
        By qtyInput = By.id("item-" + itemIndex + "-quantity");
        By priceInput = By.id("item-" + itemIndex + "-unitPrice");

        // Wait for fields to appear
        wait.until(ExpectedConditions.presenceOfElementLocated(productInput));

        driver.findElement(productInput).sendKeys(productId);
        driver.findElement(qtyInput).clear();
        driver.findElement(qtyInput).sendKeys(String.valueOf(quantity));
        driver.findElement(priceInput).clear();
        driver.findElement(priceInput).sendKeys(unitPrice);
    }

    /**
     * Submit the order form
     */
    public void submit() {
        WebElement submitButton = findElementWithFallback(SUBMIT_BUTTON, SUBMIT_BUTTON_FALLBACK);
        clickWithRetry(submitButton, 3);

        // ✅ Wait for success or error message
        wait.until(ExpectedConditions.presenceOfAnyElementLocated(
            SUCCESS_MESSAGE, ERROR_MESSAGE
        ));
    }

    /**
     * Get success message (blocks until visible)
     */
    public String getSuccessMessage() {
        WebElement message = wait.until(
            ExpectedConditions.visibilityOfElementLocated(SUCCESS_MESSAGE)
        );
        return message.getText();
    }

    /**
     * Get error message (blocks until visible)
     */
    public String getErrorMessage() {
        WebElement message = wait.until(
            ExpectedConditions.visibilityOfElementLocated(ERROR_MESSAGE)
        );
        return message.getText();
    }

    /**
     * Check if success message is displayed
     */
    public boolean isSuccessMessageDisplayed() {
        try {
            return wait.until(
                ExpectedConditions.visibilityOfElementLocated(SUCCESS_MESSAGE)
            ).isDisplayed();
        } catch (org.openqa.selenium.TimeoutException e) {
            return false;
        }
    }

    // ========== HELPER METHODS ==========

    /**
     * ✅ SELF-HEALING: Try primary locator, fallback to alternatives
     */
    private WebElement findElementWithFallback(By... locators) {
        for (By locator : locators) {
            try {
                List<WebElement> elements = driver.findElements(locator);
                if (!elements.isEmpty()) {
                    return elements.get(0);
                }
            } catch (Exception e) {
                // Try next locator
            }
        }

        throw new org.openqa.selenium.NoSuchElementException(
            "Element not found with any of the provided locators"
        );
    }

    /**
     * ✅ EXPLICIT WAIT: Wait for element to be visible
     */
    private void waitForElement(By locator) {
        wait.until(ExpectedConditions.presenceOfElementLocated(locator));
    }

    /**
     * ✅ RETRY LOGIC: Click with retries (handles stale elements)
     */
    private void clickWithRetry(WebElement element, int maxRetries) {
        int attempts = 0;
        while (attempts < maxRetries) {
            try {
                // ✅ Scroll into view before clicking
                ((org.openqa.selenium.JavascriptExecutor) driver)
                    .executeScript("arguments[0].scrollIntoView(true);", element);

                // ✅ Wait for element to be clickable
                wait.until(ExpectedConditions.elementToBeClickable(element));

                element.click();
                return;  // Success

            } catch (org.openqa.selenium.StaleElementReferenceException e) {
                // Element went stale, retry
                attempts++;
                if (attempts >= maxRetries) {
                    throw new RuntimeException("Failed to click element after " + maxRetries + " retries", e);
                }
            } catch (Exception e) {
                attempts++;
                if (attempts >= maxRetries) {
                    throw e;
                }
            }
        }
    }

    /**
     * ✅ CUSTOM WAIT CONDITION
     */
    private void waitUntil(java.util.function.Function<WebDriver, Boolean> condition, String message) {
        try {
            wait.until(condition);
        } catch (org.openqa.selenium.TimeoutException e) {
            throw new AssertionError(message, e);
        }
    }
}

/**
 * Order List Page Object
 */
public class OrderListPage {

    private final WebDriver driver;
    private final WebDriverWait wait;
    private final String baseUrl;

    private static final By CUSTOMER_FILTER_INPUT = By.id("customerIdFilter");
    private static final By FILTER_BUTTON = By.id("filterButton");
    private static final By ORDER_ID_CELLS = By.className("order-id");

    public OrderListPage(WebDriver driver, String baseUrl) {
        this.driver = driver;
        this.baseUrl = baseUrl;
        this.wait = new WebDriverWait(driver, Duration.ofSeconds(10));
    }

    public void navigate() {
        driver.navigate().to(baseUrl + "/orders");
        wait.until(ExpectedConditions.presenceOfElementLocated(ORDER_ID_CELLS));
    }

    public void filterByCustomer(String customerId) {
        WebElement filterInput = driver.findElement(CUSTOMER_FILTER_INPUT);
        filterInput.clear();
        filterInput.sendKeys(customerId);

        driver.findElement(FILTER_BUTTON).click();

        // ✅ Wait for filtered results to load
        wait.until(ExpectedConditions.stalenessOf(
            driver.findElements(ORDER_ID_CELLS).stream().findFirst().orElse(null)
        ));
        wait.until(ExpectedConditions.presenceOfElementLocated(ORDER_ID_CELLS));
    }

    public java.util.List<String> getOrderIds() {
        return driver.findElements(ORDER_ID_CELLS).stream()
            .map(WebElement::getText)
            .toList();
    }
}

