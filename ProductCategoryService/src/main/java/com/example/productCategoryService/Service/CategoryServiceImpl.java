package com.example.productCategoryService.Service;


import com.example.productCategoryService.DTO.CategoryRequestDTO;
import com.example.productCategoryService.Exception.CategoryNotFoundException;
import com.example.productCategoryService.Model.Category;
import com.example.productCategoryService.Model.State;
import com.example.productCategoryService.Repository.CategoryRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class CategoryServiceImpl implements ICategoryService {

    private final CategoryRepository repo;

    public CategoryServiceImpl(CategoryRepository repo) {
        this.repo = repo;
    }

    @Override
    public Category createCategory(CategoryRequestDTO categoryRequestDTO) {
        String name = categoryRequestDTO.getName() == null ? null : categoryRequestDTO.getName().trim();
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Category name is required");
        }

        // Check if a category with same name exists (case-insensitive)
        Optional<Category> existingOpt = repo.findByNameIgnoreCase(name);

        if (existingOpt.isPresent()) {
            Category existing = existingOpt.get();

            // If it was soft-deleted / INACTIVE -> reactivate and update fields
            if (existing.getState() == State.INACTIVE) {
                existing.setName(name); // optional, but normalize
                existing.setDescription(categoryRequestDTO.getDescription());
                existing.setState(State.ACTIVE);
                return repo.save(existing);
            }

            // Already active -> duplicate
            throw new IllegalArgumentException("Category with name '" + name + "' already exists");
        }

        // Create new category
        Category category = new Category();
        category.setName(name);
        category.setDescription(categoryRequestDTO.getDescription());
        category.setState(State.ACTIVE);

        // Guard for DB unique constraint race (optional)
        try {
            return repo.save(category);
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            // In case another thread created the same name concurrently
            throw new IllegalArgumentException("Category with name '" + name + "' already exists");
        }
    }


    @Override
    public Category getCategoryById(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new CategoryNotFoundException("Category not found with id: " + id));
    }

    @Override
    public List<Category> getAllCategories() {
        return repo.findAll();
    }

    @Override
    public Page<Category> getAllCategories(Pageable pageable) {
        return repo.findAll(pageable);
    }

    @Override
    public Category updateCategory(Long id, CategoryRequestDTO categoryRequestDTO) {
        Category existing = getCategoryById(id);
        existing.setName(categoryRequestDTO.getName());
        existing.setDescription(categoryRequestDTO.getDescription());
        return repo.save(existing);
    }

    @Override
    public boolean deleteCategory(Long id) {
        try {
            Category existing = getCategoryById(id);
            repo.delete(existing);
            return true;
        } catch (CategoryNotFoundException ex) {
            return false;
        }
    }

    @Override
    public boolean softDeleteCategory(Long id) {
        try {
            Category existing = getCategoryById(id);
            existing.setState(State.INACTIVE);
            repo.save(existing);
            return true;
        } catch (CategoryNotFoundException ex) {
            return false;
        }
    }
}
