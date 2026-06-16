package com.example.productCategoryService.DTO;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@Schema(description = "DTO to create or update a product")
public class ProductRequestDTO {

    @NotBlank(message = "Product name is required")
    @Schema(description = "Unique product name", example = "iPhone 14")
    private String name;

    @Schema(description = "Product description", example = "Latest iPhone model")
    private String description;

    @NotNull(message = "Price is required")
    @Schema(description = "Product price", example = "999.99")
    private BigDecimal price;

    @Schema(description = "Image URL for product", example = "https://example.com/img.jpg")
    private String imageUrl;

    @Schema(description = "Quantity to add/set (for create, will be used to set initial stock)", example = "10")
    private Integer quantity;

    @NotBlank(message = "Category name is required")
    @Schema(description = "Category name for the product. If category doesn't exist it will be created", example = "Electronics")
    private String categoryName;
}
