package com.example.productCategoryService.Controller;

import com.example.productCategoryService.DTO.CategoryRequestDTO;
import com.example.productCategoryService.DTO.CategoryResponseDTO;
import com.example.productCategoryService.Model.Category;
import com.example.productCategoryService.Service.ICategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/v1/category")
@Tag(name = "Category Management", description = "APIs for managing product categories - Create, Read, Update, Delete operations")
public class CategoryController {

    private final ICategoryService categoryService;

    public CategoryController(ICategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @PostMapping
    @Operation(summary = "Create a new category", description = "Creates a new product category.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Category created successfully",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = CategoryResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid input or validation error")
    })
    public ResponseEntity<CategoryResponseDTO> createCategory(@Valid @RequestBody CategoryRequestDTO request) {
        Category created = categoryService.createCategory(request);
        CategoryResponseDTO response = toResponse(created);
        URI location = URI.create(String.format("/v1/category/%d", created.getId()));
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    @Operation(summary = "Get all categories (non-paginated)", description = "Retrieves all active categories in a simple list format.")
    @ApiResponse(responseCode = "200", description = "List of categories retrieved successfully",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = CategoryResponseDTO.class)))
    public ResponseEntity<List<CategoryResponseDTO>> getAllCategories() {
        List<CategoryResponseDTO> list = categoryService.getAllCategories()
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(list);
    }

    @GetMapping("/page")
    @Operation(summary = "Get all categories with pagination", description = "Retrieves categories with pagination support. Use query parameters: page, size, sort")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Paginated list of categories retrieved successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid pagination parameters")
    })
    public ResponseEntity<Page<CategoryResponseDTO>> getAllCategoriesPaginated(
            @Parameter(description = "Page number (0-indexed)", example = "0", required = false)
            @RequestParam(defaultValue = "0") int page,

            @Parameter(description = "Page size", example = "10", required = false)
            @RequestParam(defaultValue = "10") int size,

            @Parameter(description = "Sort by field (e.g., 'name,asc' or 'createdAt,desc')", example = "id,desc", required = false)
            @RequestParam(required = false) String sort) {

        Pageable pageable = createPageable(page, size, sort);
        Page<Category> categories = categoryService.getAllCategories(pageable);
        Page<CategoryResponseDTO> response = categories.map(this::toResponse);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get category by ID", description = "Retrieves a specific category by its unique identifier.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Category found and retrieved successfully"),
            @ApiResponse(responseCode = "404", description = "Category not found with the given ID")
    })
    public ResponseEntity<CategoryResponseDTO> getCategory(
            @Parameter(description = "Category ID", example = "1", required = true)
            @PathVariable Long id) {
        Category category = categoryService.getCategoryById(id);
        return ResponseEntity.ok(toResponse(category));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update category", description = "Updates category information by ID.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Category updated successfully"),
            @ApiResponse(responseCode = "404", description = "Category not found"),
            @ApiResponse(responseCode = "400", description = "Invalid input or validation error")
    })
    public ResponseEntity<CategoryResponseDTO> updateCategory(
            @Parameter(description = "Category ID", example = "1", required = true)
            @PathVariable Long id,
            @Valid @RequestBody CategoryRequestDTO request) {
        Category updated = categoryService.updateCategory(id, request);
        return ResponseEntity.ok(toResponse(updated));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Soft delete category", description = "Marks category as inactive (soft delete). Data remains in database for recovery.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Category deleted successfully"),
            @ApiResponse(responseCode = "404", description = "Category not found")
    })
    public ResponseEntity<Void> deleteCategory(
            @Parameter(description = "Category ID", example = "1", required = true)
            @PathVariable Long id) {
        categoryService.softDeleteCategory(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}/permanent")
    @Operation(summary = "Permanently delete category", description = "Permanently deletes a category from the database.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Category permanently deleted successfully"),
            @ApiResponse(responseCode = "404", description = "Category not found")
    })
    public ResponseEntity<Void> permanentlyDeleteCategory(
            @Parameter(description = "Category ID", example = "1", required = true)
            @PathVariable Long id) {
        categoryService.deleteCategory(id);
        return ResponseEntity.noContent().build();
    }

    // Helper method to create Pageable from query params
    private Pageable createPageable(int page, int size, String sort) {
        if (sort == null || sort.isBlank()) {
            return PageRequest.of(page, size);
        }

        String[] sortParts = sort.split(",");
        String field = sortParts[0].trim();
        Sort.Direction direction = sortParts.length > 1 && sortParts[1].trim().equalsIgnoreCase("asc")
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;

        return PageRequest.of(page, size, Sort.by(direction, field));
    }

    private CategoryResponseDTO toResponse(Category c) {
        if (c == null) return null;
        CategoryResponseDTO dto = new CategoryResponseDTO();
        dto.setId(c.getId());
        dto.setName(c.getName());
        dto.setDescription(c.getDescription());
        dto.setState(c.getState() != null ? c.getState().name() : "UNKNOWN");
        dto.setCreatedAt(c.getCreatedAt());
        dto.setUpdatedAt(c.getUpdatedAt());
        return dto;
    }
}
