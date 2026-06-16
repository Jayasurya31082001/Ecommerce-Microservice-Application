package com.example.orderservice.DTO;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Schema(description = "DTO for Line item request")
public class cartItemRequestDTO {

    @NotBlank(message = "Product id is required")
    @Schema(description = "Product id", example = "1")
    private Long productId;

    @Schema(description = "Quantity to product", example = "10")
    private Integer quantity;
}
