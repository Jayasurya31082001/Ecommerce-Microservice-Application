package com.example.productCategoryService.Service;

import com.example.productCategoryService.DTO.ProductRequestDTO;
import com.example.productCategoryService.Exception.DuplicateProductException;
import com.example.productCategoryService.Exception.ProductNotFoundException;
import com.example.productCategoryService.Model.Category;
import com.example.productCategoryService.Model.Product;
import com.example.productCategoryService.Model.State;
import com.example.productCategoryService.Repository.CategoryRepository;
import com.example.productCategoryService.Repository.ProductRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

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
    public Product createProduct(ProductRequestDTO dto) {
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
                return saved;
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
            return saved;
        } catch (DataIntegrityViolationException ex) {
            // handle unique constraint race
            throw new DuplicateProductException("Product with name '" + name + "' already exists");
        }
    }

    @Override
    public Product getProductById(Long id) {
        return productRepo.findById(id)
                .orElseThrow(() -> new ProductNotFoundException("Product not found with id: " + id));
    }

    @Override
    public List<Product> getAllProducts() {
        return productRepo.findAll();
    }

    @Override
    public Page<Product> getAllProducts(Pageable pageable) {
        return productRepo.findAll(pageable);
    }

    @Override
    public Product updateProduct(Long id, ProductRequestDTO dto) {
        Product existing = getProductById(id);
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

        return productRepo.save(existing);
    }

    @Override
    public boolean deleteProduct(Long id) { // soft delete
        try {
            Product existing = getProductById(id);
            existing.setState(State.INACTIVE);
            productRepo.save(existing);
            return true;
        } catch (ProductNotFoundException ex) {
            return false;
        }
    }

    @Override
    public Product addQuantity(Long productId, int quantityToAdd) {
        if (quantityToAdd <= 0) {
            throw new IllegalArgumentException("Quantity to add must be positive");
        }
        Product existing = getProductById(productId);
        int newQty = existing.getQuantity() + quantityToAdd;
        existing.setQuantity(newQty);
        return productRepo.save(existing);
    }

    @Override
    public Product reduceQuantity(Long productId, int quantityToReduce) {
        if (quantityToReduce <= 0) {
            throw new IllegalArgumentException("Quantity to reduce must be positive");
        }
        Product existing = getProductById(productId);
        int newQty = existing.getQuantity() - quantityToReduce;
        existing.setQuantity(newQty);
        return productRepo.save(existing);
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
}
