package com.example.productCategoryService.DTO;


import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@Schema(description = "Product response DTO")
public class ProductResponseDTO {
    private Long id;
    private String name;
    private String description;
    private BigDecimal price;
    private String imageUrl;
    private int quantity;
    private Long categoryId;
    private String categoryName;
    private String state;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}