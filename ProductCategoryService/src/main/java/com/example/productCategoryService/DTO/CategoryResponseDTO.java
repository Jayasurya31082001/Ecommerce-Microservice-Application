package com.example.productCategoryService.DTO;


import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Schema(description = "DTO for category response")
public class CategoryResponseDTO {

    @Schema(description = "Unique identifier of the category", example = "1")
    private Long id;

    @Schema(description = "Name of the category", example = "Electronics")
    private String name;

    @Schema(description = "Description of the category", example = "Electronic gadgets and devices")
    private String description;

    @Schema(description = "Category state (ACTIVE/INACTIVE)", example = "ACTIVE")
    private String state;

    @Schema(description = "Category creation timestamp")
    private LocalDateTime createdAt;

    @Schema(description = "Category last update timestamp")
    private LocalDateTime updatedAt;
}
