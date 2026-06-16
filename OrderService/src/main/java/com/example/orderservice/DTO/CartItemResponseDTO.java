package com.example.orderservice.DTO;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@Schema(description = "DTO for Line item response")
public class CartItemResponseDTO {
    @Schema(description = "Unique identifier of the line item number", example = "1")
    private Long LineItemId;
    @Schema(description = "product id", example = "1")
    private Long productId;
    @Schema(description = "Quantity to product", example = "10")
    private int quantity;
    @Schema(description = "Total price for the product", example = "1000.00")
    private BigDecimal totalPrice;
}
