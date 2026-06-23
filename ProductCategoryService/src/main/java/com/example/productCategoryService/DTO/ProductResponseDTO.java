package com.example.productCategoryService.DTO;


import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Schema(description = "Product response DTO")
@NoArgsConstructor
@AllArgsConstructor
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