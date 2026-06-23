package com.example.productCategoryService.Service;

import com.example.productCategoryService.Configuration.RedisCacheConfig;
import com.example.productCategoryService.DTO.ProductRequestDTO;
import com.example.productCategoryService.DTO.ProductResponseDTO;
import com.example.productCategoryService.Exception.DuplicateProductException;
import com.example.productCategoryService.Exception.ProductNotFoundException;
import com.example.productCategoryService.Model.Category;
import com.example.productCategoryService.Model.Product;
import com.example.productCategoryService.Model.State;
import com.example.productCategoryService.Repository.CategoryRepository;
import com.example.productCategoryService.Repository.ProductRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@Transactional
public class ProductServiceImpl implements IProductService {

    private final ProductRepository productRepo;
    private final CategoryRepository categoryRepo;

    public ProductServiceImpl(ProductRepository productRepo, CategoryRepository categoryRepo) {
        this.productRepo = productRepo;
        this.categoryRepo = categoryRepo;
    }

    @Override
    public ProductResponseDTO createProduct(ProductRequestDTO dto) {
        String name = dto.getName() == null ? null : dto.getName().trim();
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Product name is required");
        }

        // Check if product exists by name (case-insensitive)
        Optional<Product> existingOpt = productRepo.findByNameIgnoreCase(name);

        // Ensure category exists (case-insensitively)
        String catName = dto.getCategoryName() == null ? null : dto.getCategoryName().trim();
        if (catName == null || catName.isBlank()) {
            throw new IllegalArgumentException("Category name is required");
        }
        Category category = categoryRepo.findByNameIgnoreCase(catName)
                .orElseGet(() -> {
                    // create new category (basic creation; state ACTIVE)
                    Category c = new Category();
                    c.setName(catName);
                    c.setDescription(null);
                    c.setState(State.ACTIVE);
                    Category saved = categoryRepo.save(c);
                    return saved;
                });

        int incomingQty = dto.getQuantity() == null ? 0 : dto.getQuantity();

        if (existingOpt.isPresent()) {
            Product existing = existingOpt.get();
            if (existing.getState() == State.INACTIVE) {
                // reactivate and update fields; add quantity
                existing.setName(name);
                existing.setDescription(dto.getDescription());
                existing.setPrice(dto.getPrice());
                existing.setImageUrl(dto.getImageUrl());
                existing.setState(State.ACTIVE);
                existing.setCategory(category);
                existing.setQuantity(existing.getQuantity() + incomingQty);
                Product saved = productRepo.save(existing);
                // ensure category products list contains the product (in memory)
                addProductToCategoryListIfNeeded(category, saved);
                return toResponse(saved);
            }
            // if active -> duplicate
            throw new DuplicateProductException("Product with name '" + name + "' already exists");
        }

        // Create new product
        Product p = new Product();
        p.setName(name);
        p.setDescription(dto.getDescription());
        p.setPrice(dto.getPrice());
        p.setImageUrl(dto.getImageUrl());
        p.setQuantity(incomingQty);
        p.setCategory(category);
        p.setState(State.ACTIVE);

        try {
            Product saved = productRepo.save(p);
            addProductToCategoryListIfNeeded(category, saved);
            return toResponse(saved);
        } catch (DataIntegrityViolationException ex) {
            // handle unique constraint race
            throw new DuplicateProductException("Product with name '" + name + "' already exists");
        }
    }

    @Override
    @Cacheable(value = RedisCacheConfig.PRODUCTS, key = "#p0")
    public ProductResponseDTO getProductById(Long id) {
        Product product= productRepo.findById(id)
                .orElseThrow(() -> new ProductNotFoundException("Product not found with id: " + id));


        return toResponse(product);
    }

    @Override
    public List<ProductResponseDTO> getAllProducts() {

        List<Product> products= productRepo.findAll();
       return products
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());

    }

    @Override
    public Page<ProductResponseDTO> getAllProducts(Pageable pageable) {

        Page<Product> products =productRepo.findAll(pageable);
        Page<ProductResponseDTO> dtoPage = products.map(this::toResponse);
        return dtoPage;
    }

    @Override
    @CachePut(value = RedisCacheConfig.PRODUCTS, key = "#p0")
    public ProductResponseDTO updateProduct(Long id, ProductRequestDTO dto) {
        Product existing =productRepo.findById(id)
                .orElseThrow(() -> new ProductNotFoundException("Product not found with id: " + id));
        if (dto.getName() != null && !dto.getName().isBlank()) existing.setName(dto.getName().trim());
        existing.setDescription(dto.getDescription());
        if (dto.getPrice() != null) existing.setPrice(dto.getPrice());
        if (dto.getImageUrl() != null) existing.setImageUrl(dto.getImageUrl());

        // handle category change
        if (dto.getCategoryName() != null && !dto.getCategoryName().isBlank()) {
            String catName = dto.getCategoryName().trim();
            Category category = categoryRepo.findByNameIgnoreCase(catName)
                    .orElseGet(() -> {
                        Category c = new Category();
                        c.setName(catName);
                        c.setState(State.ACTIVE);
                        return categoryRepo.save(c);
                    });
            existing.setCategory(category);
            addProductToCategoryListIfNeeded(category, existing);
        }

        // if quantity present in DTO, update it (replace)
        if (dto.getQuantity() != null) {
            existing.setQuantity(dto.getQuantity());
        }

        productRepo.save(existing);
        return toResponse(existing);
    }

    @Override
    @CacheEvict(value = RedisCacheConfig.PRODUCTS, key = "#p0")
    public boolean deleteProduct(Long id) { // soft delete
        try {
            Product existing =productRepo.findById(id)
                    .orElseThrow(() -> new ProductNotFoundException("Product not found with id: " + id));
            existing.setState(State.INACTIVE);
            productRepo.save(existing);
            return true;
        } catch (ProductNotFoundException ex) {
            return false;
        }
    }

    @Override
    @CacheEvict(value = RedisCacheConfig.PRODUCTS, key = "#p0")
    public ProductResponseDTO addQuantity(Long productId, int quantityToAdd) {
        if (quantityToAdd <= 0) {
            throw new IllegalArgumentException("Quantity to add must be positive");
        }
        Product existing =productRepo.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException("Product not found with id: " + productId));
        int newQty = existing.getQuantity() + quantityToAdd;
        existing.setQuantity(newQty);
         productRepo.save(existing);
         return toResponse(existing);
    }

    @Override
    @CacheEvict(value = RedisCacheConfig.PRODUCTS, key = "#p0")
    public ProductResponseDTO reduceQuantity(Long productId, int quantityToReduce) {
        if (quantityToReduce <= 0) {
            throw new IllegalArgumentException("Quantity to reduce must be positive");
        }
        Product existing =productRepo.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException("Product not found with id: " + productId));
        int newQty = existing.getQuantity() - quantityToReduce;
        existing.setQuantity(newQty);
        productRepo.save(existing);
        return toResponse(existing);
    }

    // helper to keep the in-memory relationship consistent
    private void addProductToCategoryListIfNeeded(Category category, Product product) {
        try {
            if (category.getProducts() != null && !category.getProducts().contains(product)) {
                category.getProducts().add(product);
            }
        } catch (Exception ignored) {
            // ignore NPE if category.getProducts() not initialized; JPA will handle relationship on save
        }
    }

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
}
