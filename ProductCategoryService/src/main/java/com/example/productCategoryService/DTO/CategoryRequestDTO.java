package com.example.productCategoryService.DTO;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Schema(description = "DTO for creating/updating category")
public class CategoryRequestDTO {

    @NotBlank(message = "Category name is required")
    @Schema(description = "Name of the category", example = "Electronics", required = true)
    private String name;

    @Schema(description = "Description of the category", example = "Electronic gadgets and devices", required = false)
    private String description;
}
