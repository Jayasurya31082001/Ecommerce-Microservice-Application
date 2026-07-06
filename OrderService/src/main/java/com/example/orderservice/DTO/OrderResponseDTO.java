package com.example.orderservice.DTO;


import com.example.orderservice.Model.OrderStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@AllArgsConstructor

public class OrderResponseDTO {
    private Long orderId;
    private String orderNumber;
    private OrderStatus orderStatus;
    private BigDecimal totalAmount;
    private List<LineItemResponseDTO> lineItemResponseDTOs;
    private LocalDateTime createdAt;

}
