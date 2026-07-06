package com.example.orderservice.Service;


import com.example.orderservice.Client.RestTemplateAPIClient;
import com.example.orderservice.DTO.ProductResponseDTO;
import com.example.orderservice.DTO.UserResponseDTO;
import com.example.orderservice.Model.CartItem;
import com.example.orderservice.Model.LineItem;
import com.example.orderservice.Model.Order;
import com.example.orderservice.Model.OrderStatus;
import com.example.orderservice.Repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.apache.catalina.User;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements IOrderService {
    private final OrderRepository orderRepository;
    private final RestTemplateAPIClient restTemplateAPIClient;
    private final ICartService cartService;
    @Value("${userauth.url}")
    private String userAuthUrl;
    @Value("${productcategory.url}")
    private  String productCategoryUrl;

    @Override
    public Order placeOrder(Long userId) {
        UserResponseDTO user = getUserDetails(userId);

        List<CartItem> cartItems = cartService.fetchCart(userId);

        if (cartItems.isEmpty()) throw new IllegalStateException("Cart is empty for user with id: " + userId);

        BigDecimal totalPrice = cartItems.stream()
                .map(CartItem::getTotalPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);


        Order order = new Order();
        order.setOrderNumber(generateOrderNumber());
        order.setOrderStatus(OrderStatus.CONFIRMED);
        order.setUserId(userId);
        order.setTotalAmount(totalPrice);
        List<LineItem> lineItems = cartItems.stream()
                .map(cartItem -> {
                    LineItem lineItem = new LineItem();
                    lineItem.setOrder(order);
                    lineItem.setProductId(cartItem.getProductId());
                    lineItem.setQuantity(cartItem.getQuantity());
                    lineItem.setUnitPrice(getProductDetails(cartItem.getProductId()).getPrice());
                    lineItem.setSubTotal(cartItem.getTotalPrice());
                    return lineItem;
                }).toList();
        order.setLineItems(lineItems);
        orderRepository.save(order);
        cartService.clearCart(userId);
        return order;
    }

    @Override
    public List<Order> getOrderByUserId(Long userId) {
        UserResponseDTO user = getUserDetails(userId);
        return orderRepository.findAllByUserId(userId);
    }


    public UserResponseDTO getUserDetails(Long userId) {
        ResponseEntity<UserResponseDTO> userResponseDTOResponseEntity = restTemplateAPIClient.getRequest(userAuthUrl+"/v1/user/{id}", UserResponseDTO.class, userId);
        if (userResponseDTOResponseEntity.getStatusCode().is2xxSuccessful()) {
            UserResponseDTO userResponseDTO = userResponseDTOResponseEntity.getBody();
            if (userResponseDTO == null) throw new NullPointerException("User not found with id: " + userId);
            return userResponseDTO;
        } else {
            throw new RuntimeException("Failed to fetch user information");
        }
    }

    public ProductResponseDTO getProductDetails(Long productId) {
        ResponseEntity<ProductResponseDTO> productResponseDTOResponseEntity = restTemplateAPIClient.getRequest(productCategoryUrl+"/v1/product/{id}", ProductResponseDTO.class, productId);
        if (productResponseDTOResponseEntity.getStatusCode().is2xxSuccessful()) {
            ProductResponseDTO productResponseDTO = productResponseDTOResponseEntity.getBody();
            if (productResponseDTO == null) throw new NullPointerException("Product not found with id: " + productId);
            return productResponseDTO;
        } else {
            throw new RuntimeException("Failed to fetch product information");
        }

    }
    private  String generateOrderNumber() {
        return UUID.randomUUID().toString()
                .replace("_", "")
                .substring(0, 10).toUpperCase();

    }
}