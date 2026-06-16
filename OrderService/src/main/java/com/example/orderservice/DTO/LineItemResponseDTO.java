package com.example.orderservice.DTO;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@AllArgsConstructor
public class LineItemResponseDTO {
    private Long lineItemId;
    private Long productId;
    private int quantity;
    private BigDecimal unitPrice;
    private BigDecimal subTotal;
}
