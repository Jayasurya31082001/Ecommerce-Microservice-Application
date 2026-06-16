package com.example.productCategoryService.Controller;


import com.example.productCategoryService.DTO.ProductRequestDTO;
import com.example.productCategoryService.DTO.ProductResponseDTO;
import com.example.productCategoryService.Model.Product;
import com.example.productCategoryService.Service.IProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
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
@RequestMapping("/v1/product")
@Tag(name = "Product Management", description = "APIs for creating, reading, updating, soft-deleting products and updating stock")
public class ProductController {

    private final IProductService productService;

    public ProductController(IProductService productService) {
        this.productService = productService;
    }

    @PostMapping
    @Operation(summary = "Create a product", description = "Creates a product. If the category does not exist it will be created. If a product with same name exists and is INACTIVE it will be reactivated and quantity added.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Product created",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ProductResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "Validation error or bad request"),
            @ApiResponse(responseCode = "409", description = "Duplicate product (active)"),
    })
    public ResponseEntity<ProductResponseDTO> createProduct(@Valid @RequestBody ProductRequestDTO request) {
        Product created = productService.createProduct(request);
        ProductResponseDTO response = toResponse(created);
        URI location = URI.create(String.format("/v1/product/%d", created.getId()));
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    @Operation(summary = "Get all products (non-paginated)", description = "Returns a list of all products.")
    @ApiResponse(responseCode = "200", description = "Products retrieved", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ProductResponseDTO.class)))
    public ResponseEntity<List<ProductResponseDTO>> getAllProducts() {
        List<ProductResponseDTO> list = productService.getAllProducts()
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(list);
    }

    @GetMapping("/page")
    @Operation(summary = "Get products (paginated)", description = "Return paginated products. Query params: page, size, sort (e.g. sort=name,asc)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Page of products returned"),
            @ApiResponse(responseCode = "400", description = "Invalid pagination parameters")
    })
    public ResponseEntity<Page<ProductResponseDTO>> getProductsPaginated(
            @Parameter(description = "Page number (0-indexed)", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size", example = "10") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "Sort (field,direction) e.g. name,asc", example = "createdAt,desc") @RequestParam(required = false) String sort
    ) {
        Pageable pageable = createPageable(page, size, sort);
        Page<Product> products = productService.getAllProducts(pageable);
        Page<ProductResponseDTO> dtoPage = products.map(this::toResponse);
        return ResponseEntity.ok(dtoPage);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get product by id", description = "Get a single product by its id.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Product returned", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ProductResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "Product not found")
    })
    public ResponseEntity<ProductResponseDTO> getProductById(
            @Parameter(description = "Product ID", example = "1") @PathVariable Long id) {
        Product p = productService.getProductById(id);
        return ResponseEntity.ok(toResponse(p));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update product", description = "Update product fields. If categoryName is provided it will be ensured to exist (created if missing).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Product updated", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ProductResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "Product not found"),
            @ApiResponse(responseCode = "400", description = "Validation error")
    })
    public ResponseEntity<ProductResponseDTO> updateProduct(
            @Parameter(description = "Product ID", example = "1") @PathVariable Long id,
            @Valid @RequestBody ProductRequestDTO request) {
        Product updated = productService.updateProduct(id, request);
        return ResponseEntity.ok(toResponse(updated));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Soft delete product", description = "Mark product as INACTIVE (soft delete).")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Product soft-deleted"),
            @ApiResponse(responseCode = "404", description = "Product not found")
    })
    public ResponseEntity<Void> softDeleteProduct(@PathVariable Long id) {
        productService.deleteProduct(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/restore")
    @Operation(summary = "Add quantity to product", description = "Increase product stock by the provided quantity.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Quantity added", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ProductResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid quantity (must be positive)"),
            @ApiResponse(responseCode = "404", description = "Product not found")
    })
    public ResponseEntity<ProductResponseDTO> addQuantity(
            @PathVariable Long id,
            @RequestParam int qty) {
        Product updated = productService.addQuantity(id, qty);
        return ResponseEntity.ok(toResponse(updated));
    }

    @PatchMapping("/{id}/reduce")
    @Operation(summary = "Reduce quantity of product", description = "Decrease product stock by the provided quantity.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Quantity reduced", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ProductResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid quantity (must be positive)"),
            @ApiResponse(responseCode = "404", description = "Product not found")
    })
    public ResponseEntity<ProductResponseDTO> reduceQuantity(
            @PathVariable Long id,
           @RequestParam int qty) {
        Product updated = productService.reduceQuantity(id, qty);
        return ResponseEntity.ok(toResponse(updated));
    }

// ---------- helpers ----------

    private ProductResponseDTO toResponse(Product p) {
        if (p == null) return null;
        ProductResponseDTO dto = new ProductResponseDTO();
        dto.setId(p.getId());
        dto.setName(p.getName());
        dto.setDescription(p.getDescription());
        dto.setPrice(p.getPrice());
        dto.setImageUrl(p.getImageUrl());
        dto.setQuantity(p.getQuantity());
        if (p.getCategory() != null) {
            dto.setCategoryId(p.getCategory().getId());
            dto.setCategoryName(p.getCategory().getName());
        }
        dto.setState(p.getState() != null ? p.getState().name() : null);
        dto.setCreatedAt(p.getCreatedAt());
        dto.setUpdatedAt(p.getUpdatedAt());
        return dto;
    }

    private Pageable createPageable(int page, int size, String sort) {
        if (sort == null || sort.isBlank()) {
            return PageRequest.of(page, size);
        }
        String[] parts = sort.split(",");
        String field = parts[0].trim();
        Sort.Direction direction = (parts.length > 1 && "asc".equalsIgnoreCase(parts[1].trim()))
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        return PageRequest.of(page, size, Sort.by(direction, field));
    }


}