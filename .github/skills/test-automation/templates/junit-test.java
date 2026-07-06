package com.example.orderservice.service;

import com.example.orderservice.exception.OrderNotFoundException;
import com.example.orderservice.model.entity.Order;
import com.example.orderservice.model.entity.OrderStatus;
import com.example.orderservice.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * ✅ PRODUCTION-GRADE JUNIT 5 UNIT TESTS
 *
 * Demonstrates:
 * 1. Nested test classes for organization (@Nested)
 * 2. Clear test naming and @DisplayName
 * 3. Arrange-Act-Assert pattern
 * 4. Mocking with Mockito
 * 5. Exception testing
 * 6. Parameterized tests
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("OrderService Unit Tests")
class OrderServiceTest {

    @Mock
    private OrderRepository mockOrderRepository;

    @Mock
    private EventPublisher mockEventPublisher;

    private OrderService orderService;

    @BeforeEach
    void setup() {
        // ✅ Constructor injection for dependencies
        orderService = new OrderService(mockOrderRepository, mockEventPublisher);
    }

    @Nested
    @DisplayName("getOrderById")
    class GetOrderByIdTests {

        @Test
        @DisplayName("should return order when it exists")
        void getOrderById_existingOrder_returnsOrder() {
            // Arrange
            String orderId = "order-123";
            Order expectedOrder = Order.builder()
                .id(orderId)
                .customerId("cust-1")
                .status(OrderStatus.PENDING)
                .totalPrice(new BigDecimal("100.00"))
                .createdAt(LocalDateTime.now())
                .build();

            when(mockOrderRepository.findById(orderId))
                .thenReturn(Optional.of(expectedOrder));

            // Act
            Optional<Order> result = orderService.getOrderById(orderId);

            // Assert
            assertTrue(result.isPresent());
            assertEquals(expectedOrder.getId(), result.get().getId());
            assertEquals("cust-1", result.get().getCustomerId());
            verify(mockOrderRepository).findById(orderId);
        }

        @Test
        @DisplayName("should return empty when order does not exist")
        void getOrderById_nonExistentOrder_returnsEmpty() {
            // Arrange
            when(mockOrderRepository.findById("order-nonexistent"))
                .thenReturn(Optional.empty());

            // Act
            Optional<Order> result = orderService.getOrderById("order-nonexistent");

            // Assert
            assertFalse(result.isPresent());
            verify(mockOrderRepository).findById("order-nonexistent");
        }

        @Test
        @DisplayName("should throw exception for null orderId")
        void getOrderById_nullOrderId_throwsException() {
            // Act & Assert
            assertThrows(IllegalArgumentException.class,
                () -> orderService.getOrderById(null));

            verifyNoInteractions(mockOrderRepository);
        }
    }

    @Nested
    @DisplayName("calculateTotal")
    class CalculateTotalTests {

        @Test
        @DisplayName("should sum item prices correctly")
        void calculateTotal_multipleItems_sumPrices() {
            // Arrange
            List<OrderItem> items = List.of(
                new OrderItem("prod-1", 2, new BigDecimal("50.00")),
                new OrderItem("prod-2", 3, new BigDecimal("30.00"))
            );

            // Act
            BigDecimal total = orderService.calculateTotal(items);

            // Assert
            // (2 * 50) + (3 * 30) = 100 + 90 = 190
            assertEquals(new BigDecimal("190.00"), total);
        }

        @Test
        @DisplayName("should handle zero quantity")
        void calculateTotal_zeroQuantity_ignoresItem() {
            // Arrange
            List<OrderItem> items = List.of(
                new OrderItem("prod-1", 0, new BigDecimal("50.00")),
                new OrderItem("prod-2", 2, new BigDecimal("30.00"))
            );

            // Act
            BigDecimal total = orderService.calculateTotal(items);

            // Assert
            assertEquals(new BigDecimal("60.00"), total);  // Only prod-2: 2 * 30
        }

        @Test
        @DisplayName("should return zero for empty item list")
        void calculateTotal_emptyList_returnsZero() {
            // Act
            BigDecimal total = orderService.calculateTotal(List.of());

            // Assert
            assertEquals(BigDecimal.ZERO, total);
        }

        @Test
        @DisplayName("should throw exception for negative quantity")
        void calculateTotal_negativeQuantity_throwsException() {
            // Arrange
            List<OrderItem> items = List.of(
                new OrderItem("prod-1", -5, new BigDecimal("50.00"))
            );

            // Act & Assert
            assertThrows(IllegalArgumentException.class,
                () -> orderService.calculateTotal(items));
        }

        @Test
        @DisplayName("should throw exception for null price")
        void calculateTotal_nullPrice_throwsException() {
            // Arrange
            List<OrderItem> items = List.of(
                new OrderItem("prod-1", 5, null)
            );

            // Act & Assert
            assertThrows(NullPointerException.class,
                () -> orderService.calculateTotal(items));
        }
    }

    @Nested
    @DisplayName("updateOrderStatus")
    class UpdateOrderStatusTests {

        @Test
        @DisplayName("should update status and save to repository")
        void updateOrderStatus_validStatus_updatesAndSaves() {
            // Arrange
            String orderId = "order-123";
            Order existingOrder = Order.builder()
                .id(orderId)
                .status(OrderStatus.PENDING)
                .build();

            when(mockOrderRepository.findById(orderId))
                .thenReturn(Optional.of(existingOrder));

            // Act
            orderService.updateOrderStatus(orderId, OrderStatus.CONFIRMED);

            // Assert
            assertEquals(OrderStatus.CONFIRMED, existingOrder.getStatus());
            verify(mockOrderRepository).save(existingOrder);
        }

        @Test
        @DisplayName("should throw exception for non-existent order")
        void updateOrderStatus_nonExistentOrder_throwsException() {
            // Arrange
            when(mockOrderRepository.findById("order-nonexistent"))
                .thenReturn(Optional.empty());

            // Act & Assert
            assertThrows(OrderNotFoundException.class,
                () -> orderService.updateOrderStatus("order-nonexistent", OrderStatus.CONFIRMED));

            verify(mockOrderRepository, never()).save(any());
        }

        @Test
        @DisplayName("should not allow invalid status transitions")
        void updateOrderStatus_invalidTransition_throwsException() {
            // Arrange
            Order order = Order.builder()
                .id("order-123")
                .status(OrderStatus.DELIVERED)
                .build();

            when(mockOrderRepository.findById("order-123"))
                .thenReturn(Optional.of(order));

            // Act & Assert
            // Cannot transition from DELIVERED back to PENDING
            assertThrows(IllegalStateException.class,
                () -> orderService.updateOrderStatus("order-123", OrderStatus.PENDING));
        }
    }
}

/**
 * ✅ INTEGRATION TEST WITH TESTCONTAINERS
 *
 * Tests the full flow: controller → service → repository → MySQL database
 */
@SpringBootTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@DisplayName("OrderService Integration Tests")
class OrderServiceIntegrationTest {

    @Container
    static MySQLContainer<?> mysql = new MySQLContainer<>(
        DockerImageName.parse("mysql:8.0.33")
    )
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
    @DisplayName("should persist order to MySQL database")
    @Transactional
    void createOrder_validRequest_persistsToDatabase() {
        // Arrange
        CreateOrderRequest request = new CreateOrderRequest(
            "cust-123",
            List.of(
                new OrderItemRequest("prod-1", 5, new BigDecimal("100.00"))
            )
        );

        // Act
        Order order = orderService.createOrder(request, "corr-id-1");

        // Assert - verify in database
        Order persisted = orderRepository.findById(order.getId())
            .orElseThrow(() -> new AssertionError("Order not found in database"));

        assertEquals("cust-123", persisted.getCustomerId());
        assertEquals(new BigDecimal("500.00"), persisted.getTotalPrice());
        assertEquals(OrderStatus.PENDING, persisted.getStatus());
    }

    @Test
    @DisplayName("should enforce unique constraint on order ID")
    void createOrder_duplicateId_throwsException() {
        // Arrange
        Order order = Order.builder()
            .id("order-123")
            .customerId("cust-1")
            .status(OrderStatus.PENDING)
            .totalPrice(BigDecimal.ZERO)
            .build();

        orderRepository.save(order);

        // Act & Assert
        assertThrows(DataIntegrityViolationException.class, () -> {
            Order duplicate = Order.builder()
                .id("order-123")  // Same ID
                .customerId("cust-2")
                .status(OrderStatus.PENDING)
                .totalPrice(BigDecimal.ZERO)
                .build();

            orderRepository.save(duplicate);
            flush();  // Force constraint check
        });
    }
}

// ✅ Test fixtures / test data classes

record OrderItem(String productId, int quantity, BigDecimal unitPrice) {}

record OrderItemRequest(String productId, Integer quantity, BigDecimal unitPrice) {}

record CreateOrderRequest(String customerId, List<OrderItemRequest> items) {}

interface EventPublisher {
    void publish(Object event);
}

